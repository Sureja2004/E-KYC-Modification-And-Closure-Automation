package com.secmark.scrapper;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import javax.xml.parsers.ParserConfigurationException;

import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestTemplate;
import org.xml.sax.SAXException;

import com.amazonaws.auth.DefaultAWSCredentialsProviderChain;
import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.AmazonS3Client;
import com.amazonaws.services.s3.AmazonS3ClientBuilder;
import com.amazonaws.services.s3.event.S3EventNotification;
import com.amazonaws.services.s3.model.GetObjectRequest;
import com.amazonaws.services.s3.model.S3Object;
import com.amazonaws.util.IOUtils;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.gson.Gson;
import com.secmark.scrapper.api.parser.ITextParser;
import com.secmark.scrapper.api.service.DuplicateFoundException;
import com.secmark.scrapper.api.service.PdfScrapper;
import com.secmark.scrapper.api.vo.FieldResult;
import com.secmark.scrapper.api.vo.FinalResult;
import com.secmark.scrapper.api.vo.PdfScrapperResult;
import com.secmark.scrapper.api.vo.RestVo;

/**
 * Azure Functions with Azure Blob trigger.
 */
public class BlobTriggerFunction implements RequestHandler<S3EventNotification, Context> {

    private final static Logger logger = LoggerFactory.getLogger(BlobTriggerFunction.class);
    private static final boolean RUN_SINGLE_FILE = true ; // Set true to run msain() on one PDF.
    // Local extraction diagnostics: choose one parser and set its page (1-based); 0 prints every page.
    private static final boolean PRINT_TABULA = false ;
    private static final boolean PRINT_ITEXT = false;
    private static final int DEBUG_PAGE = 1;
    private static final String LOCAL_MODIFICATION_FOLDER = "C:\\Users\\mahek\\Downloads\\Upstox\\Upstox_Modification\\mergedModi\\mod_addressForms\\";
    private static final String LOCAL_MODIFICATION_FILE = LOCAL_MODIFICATION_FOLDER + "address_with_digilocker_addressProof.pdf";
    private AmazonS3 amazonS3Client;

    private AmazonS3 getAmazonS3Client() {
        if (amazonS3Client == null) {
            AmazonS3ClientBuilder s3ClientBuilder = AmazonS3Client.builder();
            s3ClientBuilder.setCredentials(new DefaultAWSCredentialsProviderChain());
            amazonS3Client = s3ClientBuilder.build();
        }
        return amazonS3Client;
    }

    @Override
    public Context handleRequest(S3EventNotification s3EventNotification, Context context) {
        LambdaLogger logger = context.getLogger();
        logger.log("Secmark: Aug24 Received event from s3 bucket >> {}" + s3EventNotification.toJson());
        S3EventNotification.S3EventNotificationRecord eventNotificationRecord =
                s3EventNotification.getRecords().get(0);
        S3EventNotification.S3Entity s3Entity = eventNotificationRecord.getS3();
        String bucketName = s3Entity.getBucket().getName();
        logger.log("Secmark: Aug24 Bucket name >>" + bucketName);
        String s3key = s3Entity.getObject().getKey();
        logger.log("S3 key >> " + s3key);
        if(s3key!=null && s3key.contains(".json")) {
        	logger.log("Secmark: Aug24 Ignoring S3 key >> " + s3key);
        	return null;
        }
        try {
        	logger.log(" Secmark: Aug24 Before S3 bucket access ");
            S3Object s3Object = getAmazonS3Client().getObject(new GetObjectRequest(bucketName, s3key));
            logger.log("Secmark: Aug24S3 bucket access successful");
            try (InputStream inputStream = s3Object.getObjectContent()) {
                String json = this.parsePdf(logger, s3key, IOUtils.toByteArray(inputStream),
						"http://bajaj-kyc-web-env.bajajbroking.in/secmark-api/v1/kycdata", "bajaj-kyc-pdf-files", "bajaj-kyc-pdf-files", true);
            }
        } catch (Exception ex) {
        	logger.log("Exeption found while handleRequest "+ex.getMessage() );
        	ex.printStackTrace();
        }
        return null;
    }

    private  String parsePdf(LambdaLogger logger, String key, byte[] pdfBytes,String url,String sourceContainerName,String destinationContainerName, boolean cloudTriggered) {
    	//logger.log("Secmark: Aug24 Started scrapper for {} "+key);
        String json =null;
        FinalResult finalResult=new FinalResult();
        finalResult.setFilename(FilenameUtils.getBaseName(key));
        try {
            PdfScrapper pdfScrapper = new PdfScrapper();
            //logger.log("Secmark: Aug24 Started scrap() for {} "+ key);
            PdfScrapperResult result = cloudTriggered
                    ? pdfScrapper.scrap(pdfBytes, finalResult.getFilename())
                    : pdfScrapper.scrapLocal(pdfBytes, finalResult.getFilename());
            //logger.log(" Secmark: Aug24 Ended scrap() for {} "+ key);
            List<FieldResult> santizedResults=new ArrayList<>();
            if (result.getFieldResults() != null) {
                Map<String, String> originalFieldValues = new HashMap<>();
                result.getFieldResults().forEach(fr -> {
                    if (fr != null && fr.getFieldRole() != null && fr.getValue() != null) {
                        originalFieldValues.putIfAbsent(fr.getFieldRole(), fr.getValue());
                    }
                });
                if ("NuvamaModificationAddress".equals(result.getTemplateName())
                        && (StringUtils.isNotBlank(originalFieldValues.get("bankExistingName"))
                        || StringUtils.isNotBlank(originalFieldValues.get("bankNewName")))) {
                    List<String> ifscCodes = new ITextParser().extractIfscCodes(pdfBytes, 1);
                    if (!ifscCodes.isEmpty()) {
                        setFieldValueIfMissing(result.getFieldResults(), "bankExistingIfsc", ifscCodes.get(0));
                    }
                    if (ifscCodes.size() > 1) {
                        setFieldValueIfMissing(result.getFieldResults(), "bankNewIfsc", ifscCodes.get(1));
                    }
                }
                if ("NuvamaModificationAddress".equals(result.getTemplateName())) {
                    String proofCity = originalFieldValues.get("proofCityDistrict");
                    String correspondenceExistingAddress = originalFieldValues.get("correspondenceExistingAddress");
                    String correspondenceNewAddress = originalFieldValues.get("correspondenceNewAddress");
                    String permanentExistingAddress = originalFieldValues.get("permanentExistingAddress");
                    String permanentNewAddress = originalFieldValues.get("permanentNewAddress");
                    setCityFieldValue(result.getFieldResults(), "correspondenceExistingCity",
                            correspondenceExistingAddress,
                            matchProofCity(extractTrailingUppercaseCity(correspondenceExistingAddress), proofCity));
                    setCityFieldValue(result.getFieldResults(), "correspondenceNewCity",
                            correspondenceNewAddress,
                            matchProofCity(extractNewAddressCity(correspondenceNewAddress), proofCity));
                    setCityFieldValue(result.getFieldResults(), "permanentExistingCity",
                            permanentExistingAddress,
                            matchProofCity(extractTrailingUppercaseCity(permanentExistingAddress), proofCity));
                    setCityFieldValue(result.getFieldResults(), "permanentNewCity",
                            permanentNewAddress,
                            matchProofCity(extractNewAddressCity(permanentNewAddress), proofCity));
                }
                result.getFieldResults().forEach(fr -> {
                    if (fr != null) {
                        String role = fr.getFieldRole();
                        if (role != null && role.toLowerCase(Locale.ROOT).contains("date")
                                && !StringUtils.isBlank(fr.getValue())) {
                            fr.setValue(formatDateYYYYMMDD(fr.getValue()));
                        }
                        if (isAddressField(role) && !StringUtils.isBlank(fr.getValue())) {
                            fr.setValue(removeAddressLocationSuffix(fr.getValue()));
                        }
                        if (!isCombinedModificationAddressField(role)
                                && !StringUtils.isBlank(fr.getValue()) && !fr.getValue().equalsIgnoreCase("null")
                                && !isPlaceholderOnly(fr.getValue())){
                            santizedResults.add(fr);
                            //logger.log("{} - {} -> {}", fr.getFieldName(), fr.getPageNumber(), fr.getValue());
                        }

                    }
                });
                result.setFieldResults(santizedResults);
            }

            String resultString = new Gson().toJson(result);
            finalResult.setResult(resultString);
            if (Boolean.getBoolean("parser.debug")) {
                logger.log("\n Secmark: Aug24 Sending Result to store in DB  " + resultString);
            }
            //this.post(resultString,key,url,sourceContainerName,destinationContainerName);
        } catch (DuplicateFoundException e) {
            logger.log("DuplicateFoundException Error while scrapping for file " + key + e);
            PdfScrapperResult result = new PdfScrapperResult();
            result.setErrorMessage("Already Processed");
            String resultString = new Gson().toJson(result);
            finalResult.setFilename(finalResult.getFilename() + "_dupl");
            finalResult.setResult(resultString);

            //	throw new RuntimeException(e);
        } catch (ParserConfigurationException | SAXException | IOException e) {
            if (Boolean.getBoolean("parser.debug")) e.printStackTrace();
            if (cloudTriggered || Boolean.getBoolean("parser.debug")) {
                logger.log("Error while scrapping " + key + ": " + e.getMessage());
            }
            PdfScrapperResult result = new PdfScrapperResult();
            result.setErrorMessage(e.getMessage());
            String resultString = new Gson().toJson(result);
            finalResult.setResult(resultString);
            //	throw new RuntimeException(e);
        } catch (Exception e) {
            if (Boolean.getBoolean("parser.debug")) e.printStackTrace();
            if (cloudTriggered || Boolean.getBoolean("parser.debug")) {
                logger.log("Error while scrapping " + key + ": " + e.getMessage());
            }
            PdfScrapperResult result = new PdfScrapperResult();
            result.setErrorMessage(e.getMessage());
            String resultString = new Gson().toJson(result);
            finalResult.setResult(resultString);
            //	throw new RuntimeException(e);
        }
        json = new Gson().toJson(finalResult);
        return json;
    }

    private static String formatDateYYYYMMDD(String value) {
        String input = value.trim();
        DateTimeFormatter[] formats = {
                DateTimeFormatter.ISO_LOCAL_DATE,
                DateTimeFormatter.ofPattern("dd-MM-uuuu"),
                DateTimeFormatter.ofPattern("dd/MM/uuuu"),
                DateTimeFormatter.ofPattern("ddMMuuuu"),
                DateTimeFormatter.ofPattern("uuuuMMdd"),
                DateTimeFormatter.ofPattern("MM/dd/uuuu"),
                DateTimeFormatter.ofPattern("dd MMM uuuu", Locale.ENGLISH),
                new DateTimeFormatterBuilder()
                        .parseCaseInsensitive()
                        .appendPattern("dd-MMM-uuuu")
                        .toFormatter(Locale.ENGLISH)
        };
        for (DateTimeFormatter format : formats) {
            try {
                return LocalDate.parse(input, format).format(DateTimeFormatter.BASIC_ISO_DATE);
            } catch (DateTimeParseException ignored) {
                // Try the next supported date format.
            }
        }
        return input;
    }

    private static boolean isAddressField(String fieldName) {
        return fieldName != null && fieldName.matches("(?i).*(address|addressline[123])$");
    }

    private static boolean isCombinedModificationAddressField(String fieldName) {
        return fieldName != null && fieldName.matches("(?i)^(correspondence|permanent)(existing|new)address$");
    }

    /** Keep the address text in its own field; location values are extracted by their own template rules. */
    private static String removeAddressLocationSuffix(String value) {
        return value.replaceAll("(?i)\\s*(?:pin\\s*code\\s*:|city\\s*:|state\\s*:|country\\s*:).*", "")
                .replaceAll("\\s+", " ").trim();
    }

    private static String extractAddressTextBeforePinCode(String address) {
        if (address == null) return null;
        int pinCodeIndex = address.toLowerCase(Locale.ROOT).indexOf("pin code");
        return (pinCodeIndex >= 0 ? address.substring(0, pinCodeIndex) : address).trim();
    }

    private static String extractCityLabel(String address) {
        if (StringUtils.isBlank(address)) return null;
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile(
                "(?i)\\bcity\\s*:\\s*(?!state\\b|country\\b|pin\\s*code\\b)"
                        + "([a-z]+(?:\\s+(?!state\\b|country\\b|pin\\s*code\\b)[a-z]+)?)"
                        + "(?=\\s*(?:state\\s*:|country\\s*:|pin\\s*code\\s*:|$))")
                .matcher(address);
        return matcher.find() ? matcher.group(1).replaceAll("\\s+", " ").trim() : null;
    }

    private static String extractTrailingUppercaseCity(String address) {
        String addressText = extractAddressTextBeforePinCode(address);
        if (addressText == null) return null;
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("([A-Z]{3,})\\s*$").matcher(addressText);
        return matcher.find() ? matcher.group(1).trim() : null;
    }

    private static String extractNewAddressCity(String address) {
        String addressText = extractAddressTextBeforePinCode(address);
        if (addressText == null) return null;
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("-{2,}\\s*([A-Za-z][A-Za-z .'-]*?)\\s*$").matcher(addressText);
        if (matcher.find()) return matcher.group(1).trim();

        matcher = java.util.regex.Pattern.compile("([A-Z][a-z]+|[A-Z]{3,})\\s*$").matcher(addressText);
        return matcher.find() ? matcher.group(1).trim() : null;
    }

    private static String matchProofCity(String extractedCity, String proofCity) {
        if (StringUtils.isBlank(extractedCity) || StringUtils.isBlank(proofCity)) return extractedCity;
        String candidate = extractedCity.replaceAll("\\s+", "");
        String reference = proofCity.trim();
        return candidate.toLowerCase(Locale.ROOT).endsWith(reference.replaceAll("\\s+", "").toLowerCase(Locale.ROOT))
                ? reference : extractedCity;
    }

    private static void setFieldValueIfPresent(List<FieldResult> results, String fieldName, String value) {
        if (StringUtils.isBlank(value)) return;
        for (FieldResult result : results) {
            if (fieldName.equals(result.getFieldRole()) && StringUtils.isBlank(result.getValue())) {
                result.setValue(value);
            }
        }
    }

    private static void setFieldValueIfMissing(List<FieldResult> results, String fieldName, String value) {
        if (StringUtils.isBlank(value)) return;
        for (FieldResult result : results) {
            if (fieldName.equals(result.getFieldRole())) {
                if (StringUtils.isBlank(result.getValue())) result.setValue(value);
                return;
            }
        }
        FieldResult field = new FieldResult();
        field.setPageNumber("1");
        field.setFieldName(fieldName);
        field.setValue(value);
        results.add(field);
    }

    private static void setCityFieldValue(List<FieldResult> results, String fieldName,
                                          String addressSource, String fallbackValue) {
        String city = extractCityLabel(addressSource);
        if (StringUtils.isBlank(city)) city = fallbackValue;
        if (StringUtils.isBlank(city)) return;
        for (FieldResult result : results) {
            if (fieldName.equals(result.getFieldRole()) || fieldName.equals(result.getFieldName())) {
                result.setValue(city);
                return;
            }
        }
        FieldResult field = new FieldResult();
        field.setPageNumber("1");
        field.setFieldName(fieldName);
        field.setFieldRole(fieldName);
        field.setValue(city);
        results.add(field);
    }

    private static boolean isPlaceholderOnly(String value) {
        if (value == null || value.isBlank()) return true;
        String[] tokens = value.toLowerCase().split("[^a-z]+");
        boolean hasLabel = false;
        for (String token : tokens) {
            if (token.isBlank()) continue;
            if (!Set.of("address", "pin", "code", "city", "state", "country").contains(token)) {
                return false;
            }
            hasLabel = true;
        }
        return hasLabel;
    }

    private void post(final String json, final String key, final String url, final String sourceContainerName, final String destinationContainerName) {
        RestTemplate restTemplate = new RestTemplate();
        RestVo restVo = new RestVo();
        restVo.setFilename(FilenameUtils.getBaseName(key));
        restVo.setFilePath(FilenameUtils.getPath(key));
        restVo.setResult(json);
        try {
            String response = restTemplate.postForObject(url, restVo,String.class);
            logger.info("Received response from keycdata api , {} ", response);
        } catch (Exception e) {
            logger.error("Error received from api while sending result to store in db", e);
        }
    }

    public static void main(String[] args) {
        configureParserDebug();
        if (RUN_SINGLE_FILE) {
            msain(args);
            return;
        }

        BlobTriggerFunction function = new BlobTriggerFunction();
        ObjectMapper objectMapper = new ObjectMapper();
        LambdaLogger localLogger = new LambdaLogger() {
            @Override
            public void log(String message) {
                System.out.println(message);
            }

            @Override
            public void log(byte[] message) {
                // No byte-array diagnostics in the local folder runner.
            }
        };

        File folder = new File(LOCAL_MODIFICATION_FOLDER);
        List<File> files = findPdfFiles(folder);
        if (files.isEmpty()) {
            System.out.println("No PDF files found in " + LOCAL_MODIFICATION_FOLDER);
            return;
        }

        for (File file : files) {
            String fileName = FilenameUtils.getBaseName(file.getName());
            try (InputStream input = new FileInputStream(file)) {
                byte[] bytes = IOUtils.toByteArray(input);
                String json = function.parsePdf(localLogger, fileName, bytes,
                        "http://localhost:8089/v1/kycdata", "prdups", "prdups", false);
                JsonNode wrapper = objectMapper.readTree(json);
                JsonNode parsed = objectMapper.readTree(wrapper.path("result").asText());
                String jsonFileName = FilenameUtils.getBaseName(file.getName()) + ".json";
                System.out.println("=== " + jsonFileName + " ===");
                System.out.println(objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(
                        toFieldArrayJson(parsed, file.getName(), file.getParentFile().getName())));
                String error = parsed.path("errorMessage").asText("");
                if (!error.isBlank()) {
                    System.out.println("Skipped " + fileName + ": " + error);
                } else {
                    System.out.println("Processed " + fileName + " (" + parsed.path("fieldResults").size()
                            + " fields, " + parsed.path("totalPages").asInt() + " pages)");
                }
            } catch (Exception e) {
                System.out.println("Error processing " + fileName + ": " + e.getMessage());
                if (Boolean.getBoolean("parser.debug")) e.printStackTrace();
            }
        }
    }

    private static List<File> findPdfFiles(File directory) {
        List<File> pdfFiles = new ArrayList<>();
        File[] entries = directory.listFiles();
        if (entries == null) return pdfFiles;

        for (File entry : entries) {
            if (entry.isDirectory()) {
                pdfFiles.addAll(findPdfFiles(entry));
            } else if (entry.isFile() && entry.getName().toLowerCase(Locale.ROOT).endsWith(".pdf")) {
                pdfFiles.add(entry);
            }
        }
        pdfFiles.sort((left, right) -> left.getAbsolutePath().compareToIgnoreCase(right.getAbsolutePath()));
        return pdfFiles;
    }


    public static void msain(String[] args) {
        configureParserDebug();
        BlobTriggerFunction this1=new BlobTriggerFunction();
        try{
            LambdaLogger logger=new LambdaLogger() {
                @Override
                public void log(String message) {
                    System.out.println(message);
                }

                @Override
                public void log(byte[] message) {

                }
            };
            File file = new File(LOCAL_MODIFICATION_FILE);
            String fileName = FilenameUtils.getBaseName(file.getName());
            try (InputStream is = new FileInputStream(file)) {
                byte[] bytes = IOUtils.toByteArray(is);
                String json = this1.parsePdf(logger, fileName, bytes, "http://localhost:8089/v1/kycdata", "prdups", "prdups", false);
                JsonNode wrapper = new ObjectMapper().readTree(json);
                JsonNode parsed = new ObjectMapper().readTree(wrapper.path("result").asText());
                System.out.println(new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(
                        toFieldArrayJson(parsed, file.getName(), file.getParentFile().getName())));
            }

        }catch (Exception e){
            e.printStackTrace();
        }

    }

    private static void configureParserDebug() {
        System.setProperty("tabula.debug", System.getProperty("tabula.debug", Boolean.toString(PRINT_TABULA)));
        System.setProperty("itext.debug", System.getProperty("itext.debug", Boolean.toString(PRINT_ITEXT)));
        System.setProperty("parser.debug.page", System.getProperty("parser.debug.page", Integer.toString(DEBUG_PAGE)));
    }

    /** Convert parser results to the stable grouped old/new field format for every local form. */
    private static JsonNode toFieldArrayJson(JsonNode parsed, String fileName, String sourceFolder) {
        JsonNode normalized = buildFieldArrayJson(parsed, fileName, sourceFolder);
        applyTemplateOutputNames(normalized, parsed.path("fieldResults"));
        addPageIndexedESignFields(normalized, parsed.path("fieldResults"));
        addESignOnPageNumbers(normalized, parsed.path("fieldResults"));
        return normalized;
    }

    private static void addESignOnPageNumbers(JsonNode output, JsonNode sourceFields) {
        if (!(output instanceof com.fasterxml.jackson.databind.node.ObjectNode outputObject)
                || !output.path("fields").isArray()) return;

        com.fasterxml.jackson.databind.node.ArrayNode outputFields =
                (com.fasterxml.jackson.databind.node.ArrayNode) outputObject.path("fields");
        for (int i = outputFields.size() - 1; i >= 0; i--) {
            JsonNode field = outputFields.get(i);
            if ("common".equals(field.path("group").asText())
                    && "esignOnPageNumbers".equals(field.path("name").asText())) {
                outputFields.remove(i);
            }
        }

        java.util.SortedSet<Integer> pageNumbers = new java.util.TreeSet<>();
        if (!"DDPI".equals(output.path("formType").asText())) {
            for (JsonNode source : sourceFields) {
                if (!isESignPageResult(source)
                        || source.path("value").asText("").isBlank()) continue;
                String page = source.path("pageNumber").asText("").trim();
                if (!page.matches("\\d+")) continue;
                int pageNumber = Integer.parseInt(page);
                if (pageNumber > 0) pageNumbers.add(pageNumber);
            }

            for (JsonNode field : outputFields) {
                if (!"common".equals(field.path("group").asText("") )
                        || field.path("newValue").asText("").isBlank()) continue;
                String name = field.path("name").asText("");
                java.util.regex.Matcher pageMatcher = java.util.regex.Pattern
                        .compile("(?i)^esign(?:name|date).*?(\\d+)$").matcher(name);
                if (pageMatcher.matches()) pageNumbers.add(Integer.parseInt(pageMatcher.group(1)));
            }
        }

        com.fasterxml.jackson.databind.node.ObjectNode field = outputFields.addObject();
        field.put("group", "common");
        field.put("name", "esignOnPageNumbers");
        field.putNull("oldValue");
        com.fasterxml.jackson.databind.node.ArrayNode pageArray = field.putArray("newValue");
        for (Integer page : pageNumbers) pageArray.add(page);
        field.put("isModified", false);
    }

    private static void addPageIndexedESignFields(JsonNode output, JsonNode sourceFields) {
        if (!(output instanceof com.fasterxml.jackson.databind.node.ObjectNode outputObject)
                || !output.path("fields").isArray()) return;
        com.fasterxml.jackson.databind.node.ArrayNode outputFields =
                (com.fasterxml.jackson.databind.node.ArrayNode) outputObject.path("fields");
        for (int i = outputFields.size() - 1; i >= 0; i--) {
            JsonNode field = outputFields.get(i);
            if ("common".equals(field.path("group").asText())
                    && field.path("name").asText().matches("(?i)^esign(name|date).*$")) {
                outputFields.remove(i);
            }
        }
        for (JsonNode source : sourceFields) {
            String extractionType = source.path("extractionType").asText("");
            if (!isESignExtractionType(extractionType)) continue;
            String sourceRole = source.path("fieldRole").asText(source.path("fieldName").asText(""));
            if ("DDPI".equals(output.path("formType").asText())
                    && Set.of("esignName", "esignDate", "eSignName", "eSignDate").contains(sourceRole)) continue;
            String page = source.path("pageNumber").asText("");
            String value = source.path("value").asText("");
            if (!page.matches("\\d+") || value.isBlank()) continue;
            String configuredName = source.path("outputName").asText("");
            String indexedName = renderPageIndexedName(configuredName,
                    source.path("fieldName").asText(""), page);
            String group = source.path("outputGroup").asText("common");
            if (indexedName.isBlank()) continue;
            String transformedValue = applyTemplateOutputTransform(source, value.trim());
            if ("DDPI".equals(output.path("formType").asText())
                    && extractionType.toLowerCase(Locale.ROOT).contains("date")) {
                transformedValue = normalizeClosureDate(transformedValue);
            }
            if (!hasOutputField(outputFields, group.isBlank() ? "common" : group, indexedName)) {
                addField(outputFields, group.isBlank() ? "common" : group, indexedName, null, transformedValue);
            }
            String fallbackField = source.path("fallbackValueField").asText("").trim();
            if (!fallbackField.isBlank()) {
                String signer = firstConfiguredFallbackValue(sourceFields, fallbackField);
                if (signer != null) {
                    String signerTemplate = configuredName.isBlank()
                            ? source.path("fieldName").asText("").replaceFirst("(?i)date", "Name")
                            : configuredName.replaceFirst("(?i)date", "Name");
                    String signerName = renderPageIndexedName(signerTemplate, signerTemplate, page);
                    if (!signerName.isBlank() && !hasOutputField(outputFields,
                            group.isBlank() ? "common" : group, signerName)) {
                        addField(outputFields, group.isBlank() ? "common" : group,
                                signerName, null, signer.trim());
                    }
                }
            }
            String fallbackPages = source.path("fallbackPages").asText("").trim();
            if (!fallbackPages.isBlank()) {
                for (String fallbackPage : fallbackPages.split(",")) {
                    String targetPage = fallbackPage.trim();
                    if (!targetPage.matches("\\d+")) continue;
                    String fallbackName = renderPageIndexedName(configuredName,
                            source.path("fieldName").asText(""), targetPage);
                    if (!fallbackName.isBlank() && !hasOutputField(outputFields,
                            group.isBlank() ? "common" : group, fallbackName)) addField(outputFields,
                            group.isBlank() ? "common" : group, fallbackName, null, transformedValue);
                    if (!fallbackField.isBlank()) {
                        String signer = firstConfiguredFallbackValue(sourceFields, fallbackField);
                        String signerTemplate = configuredName.isBlank()
                                ? source.path("fieldName").asText("").replaceFirst("(?i)date", "Name")
                                : configuredName.replaceFirst("(?i)date", "Name");
                        String signerName = renderPageIndexedName(signerTemplate, signerTemplate, targetPage);
                        if (signer != null && !signerName.isBlank()
                                && !hasOutputField(outputFields, group.isBlank() ? "common" : group, signerName)) {
                            addField(outputFields, group.isBlank() ? "common" : group,
                                    signerName, null, signer.trim());
                        }
                    }
                }
            }
        }
    }

    private static boolean isESignExtractionType(String type) {
        String normalized = type == null ? "" : type.replaceAll("[^A-Za-z]", "").toLowerCase(Locale.ROOT);
        return "esign".equals(normalized) || "esigndate".equals(normalized)
                || "esigndatetime".equals(normalized);
    }

    private static String firstConfiguredFallbackValue(JsonNode sourceFields, String configuredNames) {
        for (String name : configuredNames.split(",")) {
            String value = firstFieldText(sourceFields, name.trim());
            if (StringUtils.isNotBlank(value)) return value;
        }
        return null;
    }

    private static String renderPageIndexedName(String configuredName, String fieldName, String page) {
        if (StringUtils.isBlank(configuredName)) return fieldName;
        return configuredName.contains("{page}")
                ? configuredName.replace("{page}", page) : configuredName;
    }

    private static boolean isESignPageResult(JsonNode source) {
        if (isESignExtractionType(source.path("extractionType").asText(""))) return true;
        for (String metadataName : new String[]{"fieldName", "fieldRole", "outputField", "outputName"}) {
            String name = source.path(metadataName).asText("").replaceAll("[^A-Za-z]", "")
                    .toLowerCase(Locale.ROOT);
            if (name.contains("esign") && (name.contains("name") || name.contains("date"))) return true;
        }
        return false;
    }

    private static void applyTemplateOutputNames(JsonNode output, JsonNode sourceFields) {
        if (!(output instanceof com.fasterxml.jackson.databind.node.ObjectNode outputObject)
                || !output.path("fields").isArray()) return;
        Map<String, String> configuredNames = new HashMap<>();
        for (JsonNode source : sourceFields) {
            String group = source.path("outputGroup").asText("");
            String field = source.path("outputField").asText("");
            String outputName = source.path("outputName").asText("");
            if (!group.isBlank() && !field.isBlank() && !outputName.isBlank()) {
                configuredNames.put(group + "\u0000" + field, outputName);
            }
        }
        JsonNode outputFields = outputObject.path("fields");
        for (JsonNode outputField : outputFields) {
            if (outputField instanceof com.fasterxml.jackson.databind.node.ObjectNode fieldObject) {
                String key = fieldObject.path("group").asText("") + "\u0000"
                        + fieldObject.path("name").asText("");
                String configuredName = configuredNames.get(key);
                if (configuredName != null) fieldObject.put("name", configuredName);
            }
        }
    }

    private static JsonNode buildFieldArrayJson(JsonNode parsed, String fileName, String sourceFolder) {
        ObjectMapper mapper = new ObjectMapper();
        com.fasterxml.jackson.databind.node.ObjectNode output = mapper.createObjectNode();
        output.put("sourceFile", fileName);
        String template = parsed.path("templateName").asText("");
        String formType = "NuvamaDDPI".equals(template) ? "Nuvama DDPI"
                : "NuvamaNomination".equals(template) ? "Nuvama nomination form"
                : "BajajNomination".equals(template) ? "Bajaj nomination form"
                : "FyersAccountClosureForm".equals(template) ? "Account Closure Form"
                : "FyersDDPI".equals(template) ? "Fyers DDPI"
                : "FyersNominationForm".equals(template) ? "Fyers nomination form"
                : "FyersKYC".equals(template) ? "Fyers KYC"
                : template.startsWith("Bajaj") ? "Bajaj account modification"
                : template.startsWith("Nuvama") ? "Nuvama account modification"
                : template.startsWith("Upstox") ? "Upstox account modification" : template;
        output.put("formType", formType);
        String modificationType = inferModificationType(fileName, parsed, sourceFolder);
        output.put("modificationType", modificationType);
        JsonNode fields = parsed.path("fieldResults");
        com.fasterxml.jackson.databind.node.ArrayNode outputFields = output.putArray("fields");
        if (!parsed.path("errorMessage").isMissingNode()) {
            output.set("errorMessage", parsed.path("errorMessage"));
            return output;
        }
        if ("BajajNomination".equals(template)) {
            addFieldIfPresent(outputFields, "common", "nominationDate",
                    firstFieldText(fields, "nominationDate"));
            addFieldIfPresent(outputFields, "common", "uccCode", firstFieldText(fields, "uccCode"));
            addFieldIfPresent(outputFields, "common", "dpId", firstFieldText(fields, "dpId"));
            addFieldIfPresent(outputFields, "common", "clientId", firstFieldText(fields, "clientId"));
            addFieldIfPresent(outputFields, "common", "holderName", firstFieldText(fields, "holderName"));
            addFieldIfPresent(outputFields, "common", "eSignPresent", firstFieldText(fields, "eSignPresent"));
            for (int nominee = 1; nominee <= 3; nominee++) {
                String prefix = "nominee" + nominee;
                addFieldIfPresent(outputFields, "nomination", prefix + "Name",
                        firstFieldText(fields, prefix + "Name"));
                addFieldIfPresent(outputFields, "nomination", prefix + "Relationship",
                        firstFieldText(fields, prefix + "Relationship"));
                addFieldIfPresent(outputFields, "nomination", prefix + "SharePercentage",
                        firstFieldText(fields, prefix + "SharePercentage"));
                addFieldIfPresent(outputFields, "nomination", prefix + "DateOfBirth",
                        firstFieldText(fields, prefix + "DateOfBirth"));
                addFieldIfPresent(outputFields, "nomination", prefix + "Mobile",
                        firstFieldText(fields, prefix + "Mobile"));
                addFieldIfPresent(outputFields, "nomination", prefix + "Email",
                        firstFieldText(fields, prefix + "Email"));
                String address = removeAddressComponents(firstFieldText(fields, prefix + "Address"),
                        firstFieldText(fields, prefix + "City"), firstFieldText(fields, prefix + "State"),
                        firstFieldText(fields, prefix + "Country"), firstFieldText(fields, prefix + "PinCode"));
                addFieldIfPresent(outputFields, "nomination", prefix + "Address", address);
                addFieldIfPresent(outputFields, "nomination", prefix + "City",
                        firstFieldText(fields, prefix + "City"));
                addFieldIfPresent(outputFields, "nomination", prefix + "State",
                        firstFieldText(fields, prefix + "State"));
                if (firstFieldText(fields, prefix + "Name") != null) {
                    addFieldIfPresent(outputFields, "nomination", prefix + "Country",
                            firstFieldText(fields, prefix + "Country"));
                }
                addFieldIfPresent(outputFields, "nomination", prefix + "PinCode",
                        firstFieldText(fields, prefix + "PinCode"));
            }
            return output;
        }
        if ("Account Closure Form".equals(template) || "FyersAccountClosureForm".equals(template)) {
            if (!"FyersAccountClosureForm".equals(template)) {
                addField(outputFields, "common", "uccCode", null, firstFieldText(fields, "uccCode"));
            }
            addField(outputFields, "common", "dpId", null, firstFieldText(fields, "dpId"));
            addField(outputFields, "common", "clientId", null, firstFieldText(fields, "clientId"));
            addField(outputFields, "common", "holderName", null, combineHolderNames(fields));
            if ("FyersAccountClosureForm".equals(template)) {
                String city = firstFieldText(fields, "correspondenceCity");
                String state = firstFieldText(fields, "correspondenceState");
                String pincode = firstFieldText(fields, "correspondencePinCode");
                String country = firstFieldText(fields, "correspondenceCountry");
                String address = stripAddressComponents(firstFieldText(fields, "correspondenceAddress"),
                        city, state, country, pincode);
                addField(outputFields, "common", "correspondenceAddress", null, address);
                addFieldIfPresent(outputFields, "common", "city", city);
                addFieldIfPresent(outputFields, "common", "state", state);
                addFieldIfPresent(outputFields, "common", "country", country);
                addFieldIfPresent(outputFields, "common", "pincode", pincode);
            } else {
                addField(outputFields, "common", "correspondenceAddress", null,
                        firstFieldText(fields, "correspondenceAddress"));
            }
            String closureReason = firstFieldText(fields, "closureReason");
            if (closureReason != null) closureReason = closureReason.replaceAll("\\s+", " ").trim();
            addField(outputFields, "common", "closureReason", null, closureReason);
            if ("FyersAccountClosureForm".equals(template)) {
                addField(outputFields, "common", "esignName", null, firstFieldText(fields, "eSignName"));
                addField(outputFields, "common", "esignDate", null,
                        normalizeClosureDate(firstFieldText(fields, "eSignDate")));
            } else if ("Account Closure Form".equals(template)) {
                addField(outputFields, "common", "eSignPresent", null, isClosureESignValid(fields));
                addField(outputFields, "common", "esignName", null, firstFieldText(fields, "eSignName"));
                addField(outputFields, "common", "esignDate", null,
                        normalizeClosureDate(firstFieldText(fields, "eSignDate")));
            }
            return output;
        }
        Set<String> consumed = new java.util.HashSet<>();
        for (JsonNode configuredField : fields) {
            if (StringUtils.isNotBlank(configuredField.path("outputGroup").asText(""))) {
                consumed.add(configuredField.path("fieldRole")
                        .asText(configuredField.path("fieldName").asText("")));
            }
        }
        String[] commonFields = template.startsWith("Bajaj")
                ? new String[]{"eSignPresent", "boId", "uccCode", "dpId", "clientId", "pan",
                "name", "holderName", "eSignDate", "modificationDate"}
                : template.startsWith("Upstox")
                ? new String[]{"eSignPresent", "boId", "uccCode", "dpId", "clientId", "pan",
                "name", "eSignDate", "esignName", "esignDate", "modificationDate"}
                : new String[]{"eSignPresent", "boId", "uccCode", "name", "eSignDate", "modificationDate"};
        for (String field : commonFields) {
            if (template.startsWith("Upstox") && hasTemplateOutputMapping(fields, field)) continue;
            String value = firstFieldText(fields, field);
            if (value != null) {
                String outputName = "name".equals(field) ? "holderName" : field;
                if (("NuvamaNormalClosure".equals(template) || "NuvamaClosureTransfer".equals(template))
                        && "eSignDate".equals(field)) {
                    outputName = "esignDate";
                }
                addField(outputFields, "common", outputName, null, value);
                consumed.add(field);
            }
        }
        if (template.startsWith("Bajaj")
                && !"true".equalsIgnoreCase(firstFieldText(fields, "eSignPresent"))) {
            consumed.add("eSignName");
        }
        boolean stripCityFromAddress = "NuvamaModificationAddress".equals(template);
        addAddressFields(outputFields, fields, "correspondenceAddress", "correspondence", consumed,
                stripCityFromAddress);
        addAddressFields(outputFields, fields, "permanentAddress", "permanent", consumed,
                stripCityFromAddress);
        addProofFields(outputFields, fields, consumed,
                !"NuvamaModificationAddress".equals(template));

        boolean upstoxBankModification = template.startsWith("Upstox")
                && "Bank Details".equals(modificationType);
        if (upstoxBankModification) {
            consumed.add("existingMobileNumber");
            consumed.add("newMobileNumber");
        } else {
            addPairedField(outputFields, fields, consumed, "contact", "mobileNumber",
                    "existingMobileNumber", "newMobileNumber");
        }
        if (template.startsWith("Bajaj")
                && FilenameUtils.getBaseName(fileName).equalsIgnoreCase("ONL140")) {
            consumed.add("existingEmailID");
            consumed.add("newEmailID");
        } else {
            addPairedField(outputFields, fields, consumed, "contact", "emailID",
                    "existingEmailID", "newEmailID");
        }
        addPairedField(outputFields, fields, consumed, "bank", "name",
                "bankExistingName", "bankNewName");
        addPairedField(outputFields, fields, consumed, "bank", "address",
                "bankExistingAddress", "bankNewAddress");
        addPairedField(outputFields, fields, consumed, "bank", "accountNumber",
                "bankExistingAccountNumber", "bankNewAccountNumber");
        addPairedField(outputFields, fields, consumed, "bank", "ifsc",
                "bankExistingIfsc", "bankNewIfsc");

        for (JsonNode field : fields) {
            String name = field.path("fieldRole").asText(field.path("fieldName").asText(""));
            String value = field.path("value").asText("");
            if (!field.path("outputEnabled").asBoolean(true)
                    || name.isBlank() || value.isBlank() || consumed.contains(name) || "photo".equals(name)) continue;
            if ("ReKyc".equals(template) && "physicalSignaturePage".equals(name)) continue;
            String group = "common";
            String attribute = name;
            if (StringUtils.isNotBlank(field.path("outputGroup").asText(""))) {
                group = field.path("outputGroup").asText("");
            }
            if (StringUtils.isNotBlank(field.path("outputField").asText(""))) {
                attribute = field.path("outputField").asText("");
            } else if (name.startsWith("bank")) {
                group = "bank";
                attribute = name.substring(4);
                attribute = Character.toLowerCase(attribute.charAt(0)) + attribute.substring(1);
            } else if (name.startsWith("existing") || name.startsWith("new")) {
                String prefix = name.startsWith("existing") ? "existing" : "new";
                group = "contact";
                attribute = name.substring(prefix.length());
                attribute = Character.toLowerCase(attribute.charAt(0)) + attribute.substring(1);
            }
            if ("FyersKYC".equals(template) && "correspondenceAddress".equals(name)) {
                value = stripAddressComponents(value, firstFieldText(fields, "city"),
                        firstFieldText(fields, "state"), firstFieldText(fields, "country"),
                        firstFieldText(fields, "pincode"));
            }
            value = applyTemplateOutputTransform(field, value);
            if (hasOutputField(outputFields, group, attribute)) {
                consumed.add(name);
                continue;
            }
            addField(outputFields, group, attribute, null, value);
            consumed.add(name);
        }
        addConfiguredTemplateFields(outputFields, fields, template);
        return output;
    }

    /**
     * Include template-declared fields in the grouped output without requiring a
     * brand-specific output branch. Add outputGroup and outputField to a template
     * field in its XML to opt it into this path.
     */
    private static void addConfiguredTemplateFields(com.fasterxml.jackson.databind.node.ArrayNode output,
                                                    JsonNode sourceFields, String template) {
        for (JsonNode source : sourceFields) {
            String group = source.path("outputGroup").asText("").trim();
            String name = source.path("outputField").asText("").trim();
            if (name.isBlank()) name = source.path("fieldRole").asText(source.path("fieldName").asText(""));
            String outputName = source.path("outputName").asText("").trim();
            String value = source.path("value").asText("").trim();
            if (!source.path("outputEnabled").asBoolean(true)
                    || group.isBlank() || name.isBlank() || value.isBlank()
                    || outputName.contains("{page}")
                    || isESignExtractionType(source.path("extractionType").asText(""))) continue;

            String sourceRole = source.path("fieldRole").asText(source.path("fieldName").asText(""));
            if ("FyersKYC".equals(template) && "correspondenceAddress".equals(sourceRole)) {
                // Preserve location details printed within the Fyers address lines.
                value = value.replaceAll("\\s+", " ")
                        .replaceAll("(?:,\\s*){2,}", ", ")
                        .replaceAll("^[,\\s]+|[,\\s]+$", "").trim();
                // PDF text order can place the following city/district values before
                // their labels. Drop that repeated tail after the PIN when identifiable.
                var pin = java.util.regex.Pattern.compile("\\b\\d{6}\\b").matcher(value);
                while (pin.find()) {
                    String tail = value.substring(pin.end());
                    if (!tail.isBlank() && StringUtils.isBlank(stripAddressComponents(tail,
                            firstFieldText(sourceFields, "city"), firstFieldText(sourceFields, "state"),
                            firstFieldText(sourceFields, "country")))) {
                        value = value.substring(0, pin.end()).trim();
                        break;
                    }
                }
            }

            String finalName = outputName.isBlank() ? name : outputName;
            if (!hasOutputField(output, group, finalName)) {
                addField(output, group, finalName, null, applyTemplateOutputTransform(source, value));
            }
        }
    }

    private static boolean hasOutputField(JsonNode outputFields, String group, String name) {
        for (JsonNode field : outputFields) {
            if (group.equals(field.path("group").asText("") )
                    && name.equals(field.path("name").asText(""))) return true;
        }
        return false;
    }

    private static String applyTemplateOutputTransform(JsonNode source, String value) {
        String transform = source.path("outputTransform").asText("").trim();
        if (transform.isBlank()) return value;
        switch (transform.toLowerCase(Locale.ROOT)) {
            case "nominationdate":
                return normalizeNominationDate(value);
            case "ensureindpid":
                return normalizeNuvamaDpId(value);
            case "nomineedobtext":
                return normalizeNomineeDateOfBirth(value);
            case "dateyyyymmdd":
                return normalizeClosureDate(value);
            case "trim":
                return value == null ? null : value.trim();
            default:
                return value;
        }
    }

    private static void addPairedField(com.fasterxml.jackson.databind.node.ArrayNode output, JsonNode fields,
                                       Set<String> consumed, String group, String name,
                                       String oldFieldName, String newFieldName) {
        String oldValue = firstFieldText(fields, oldFieldName);
        String newValue = firstFieldText(fields, newFieldName);
        consumed.add(oldFieldName);
        consumed.add(newFieldName);
        if (oldValue != null || newValue != null) {
            addField(output, group, name, oldValue, newValue);
        }
    }

    private static String inferModificationType(String fileName, JsonNode parsed, String sourceFolder) {
        String file = fileName.toLowerCase(Locale.ROOT);
        String template = parsed.path("templateName").asText("");
        if ("ReKyc".equals(template)) return "ReKyc";
        if ("FyersAccountClosureForm".equals(template)) return "Account Closure Form";
        if ("FyersDDPI".equals(template)) return "DDPI";
        if ("FyersNominationForm".equals(template)) return "Nomination";
        if ("FyersKYC".equals(template)) return "KYC";
        if ("NuvamaClosureTransfer".equals(template)) return "Closure cum Transfer";
        if ("NuvamaNormalClosure".equals(template)) return "Normal Closure";
        if ("NuvamaDDPI".equals(template)) return "DDPI";
        if ("NuvamaNomination".equals(template)) return "Nomination";
        if ("BajajNomination".equals(template)) return "Nomination";
        if (template.startsWith("Bajaj")) {
            if (file.matches(".*_a(?:\\.|$).*")) return "Correspondence & Permanent Address";
            if (file.matches(".*_b(?:\\.|$).*")) return "Bank Details";
            if (file.matches(".*_m(?:\\.|$).*")) return "Mobile Number";
            if (file.matches(".*_e(?:\\.|$).*")) return "Email ID";
            if (file.matches(".*_n(?:\\.|$).*")) return "Nomination";
            return "Account Modification";
        }
        if (template.startsWith("Upstox")) {
            String folder = sourceFolder.toLowerCase(Locale.ROOT);
            if (folder.contains("address")) return "Correspondence & Permanent Address";
            if (folder.contains("bank")) return "Bank Details";
            if (folder.contains("mobile")) return "Mobile Number";
            if (folder.contains("email")) return "Email ID";
            if (file.matches(".*_a(?:\\.|$).*")) return "Correspondence & Permanent Address";
            if (file.matches(".*_b(?:\\.|$).*")) return "Bank Details";
            if (file.matches(".*_m(?:\\.|$).*")) return "Mobile Number";
            if (file.matches(".*_e(?:\\.|$).*")) return "Email ID";
            return "Account Modification";
        }
        if (file.contains("address")) return "Correspondence & Permanent Address";
        if (file.contains("bank")) return "Bank Details";
        if (file.contains("mobile") || file.contains("email")) return "Mobile & Email";
        if (file.contains("nomination")) return "Nomination";
        return parsed.path("templateName").asText("Account modification");
    }

    private static void addProofFields(com.fasterxml.jackson.databind.node.ArrayNode output, JsonNode fields,
                                       Set<String> consumed, boolean includeInOutput) {
        String[][] mappings = {{"addressAsPerProofAddressLine1", "addressLine1"},
                {"addressAsPerProofAddressLine2", "addressLine2"},
                {"addressAsPerProofAddressLine3", "addressLine3"},
                {"proofCityDistrict", "cityOrDistrict"}, {"proofPinCode", "pincode"}, {"proofState", "state"}};
        for (String[] mapping : mappings) {
            String value = firstFieldText(fields, mapping[0]);
            if (includeInOutput && value != null) {
                addField(output, "addressAsPerProof", mapping[1], null, value);
            }
            consumed.add(mapping[0]);
        }
    }

    private static void addAddressFields(com.fasterxml.jackson.databind.node.ArrayNode output, JsonNode fields,
                                         String group, String prefix, Set<String> consumed,
                                         boolean stripCityFromAddress) {
        String existingPrefix = prefix + "Existing";
        String newPrefix = prefix + "New";
        String existingCity = stripCityFromAddress ? firstFieldText(fields, existingPrefix + "City") : null;
        String newCity = stripCityFromAddress ? firstFieldText(fields, newPrefix + "City") : null;
        for (int line = 1; line <= 3; line++) {
            String existing = firstFieldText(fields, existingPrefix + "AddressLine" + line);
            String newValue = firstFieldText(fields, newPrefix + "AddressLine" + line);
            consumed.add(existingPrefix + "AddressLine" + line);
            consumed.add(newPrefix + "AddressLine" + line);
            if (existing != null) {
                existing = removeLocationSuffix(existing);
                if (stripCityFromAddress) existing = removeTrailingCitySuffix(existing, existingCity);
            }
            if (newValue != null) {
                newValue = removeLocationSuffix(newValue);
                if (stripCityFromAddress) newValue = removeTrailingCitySuffix(newValue, newCity);
            }
            addFieldIfEitherPresent(output, group, "addressLine" + line, existing, newValue);
        }
        for (String attribute : new String[]{"City", "State", "Country", "PinCode"}) {
            String existing = firstFieldText(fields, existingPrefix + attribute);
            String newValue = firstFieldText(fields, newPrefix + attribute);
            consumed.add(existingPrefix + attribute);
            consumed.add(newPrefix + attribute);
            String name = "PinCode".equals(attribute) ? "pinCode" : Character.toLowerCase(attribute.charAt(0)) + attribute.substring(1);
            addFieldIfEitherPresent(output, group, name, existing, newValue);
        }
    }

    private static void addFieldIfEitherPresent(com.fasterxml.jackson.databind.node.ArrayNode fields, String group,
                                                String name, String oldValue, String newValue) {
        if (StringUtils.isNotBlank(oldValue) || StringUtils.isNotBlank(newValue)) {
            addField(fields, group, name, oldValue, newValue);
        }
    }

    private static void addField(com.fasterxml.jackson.databind.node.ArrayNode fields, String group, String name,
                                 String oldValue, String newValue) {
        com.fasterxml.jackson.databind.node.ObjectNode field = fields.addObject();
        field.put("group", group);
        field.put("name", name);
        if (oldValue == null) field.putNull("oldValue"); else field.put("oldValue", oldValue);
        if (newValue == null) field.putNull("newValue"); else field.put("newValue", newValue);
        field.put("isModified", oldValue != null && newValue != null && !oldValue.equals(newValue));
    }

    private static void addFieldIfPresent(com.fasterxml.jackson.databind.node.ArrayNode fields, String group,
                                          String name, String value) {
        if (value != null && !value.isBlank()) {
            addField(fields, group, name, null, value);
        }
    }

    private static String normalizeNominationDate(String value) {
        if (value == null) return null;
        String normalized = value.replaceAll("(\\d)D(\\d)D(\\d)M(\\d)M(\\d)Y(\\d)Y(\\d)Y(\\d)Y",
                "$5$6$7$8$3$4$1$2");
        if (!normalized.equals(value)) return normalized;
        if (value.matches("\\d{2}[-/]\\d{2}[-/]\\d{4}")) {
            return value.replaceFirst("(\\d{2})[-/](\\d{2})[-/](\\d{4})", "$3$2$1");
        }
        if (value.matches("\\d{8}")) {
            return value.substring(4) + value.substring(2, 4) + value.substring(0, 2);
        }
        return value;
    }

    private static String normalizeNomineeDateOfBirth(String value) {
        if (value == null) return null;
        try {
            LocalDate date = LocalDate.parse(value.trim(),
                    DateTimeFormatter.ofPattern("d-MMM-uuuu", Locale.ENGLISH));
            return date.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        } catch (DateTimeParseException exception) {
            return value.trim();
        }
    }

    private static String combineHolderNames(JsonNode fields) {
        List<String> names = new ArrayList<>();
        for (String fieldName : new String[]{"holder1Name", "holder2Name", "holder3Name"}) {
            String name = firstFieldText(fields, fieldName);
            if (StringUtils.isNotBlank(name)) names.add(name);
        }
        return names.isEmpty() ? null : String.join(", ", names);
    }

    private static String normalizeClosureDate(String value) {
        if (value == null || value.isBlank()) return value;
        String trimmed = value.trim();
        DateTimeFormatter[] formats = {
                DateTimeFormatter.ofPattern("d-MMMM-uuuu", Locale.ENGLISH),
                DateTimeFormatter.ofPattern("d-MMM-uuuu", Locale.ENGLISH),
                DateTimeFormatter.ofPattern("d-MM-uuuu", Locale.ENGLISH),
                DateTimeFormatter.ofPattern("d/MM/uuuu", Locale.ENGLISH),
                DateTimeFormatter.ofPattern("uuuuMMdd", Locale.ENGLISH),
                DateTimeFormatter.ISO_LOCAL_DATE
        };
        for (DateTimeFormatter format : formats) {
            try {
                return LocalDate.parse(trimmed, format).format(DateTimeFormatter.BASIC_ISO_DATE);
            } catch (DateTimeParseException ignored) {
                // Try the next supported closure or e-sign date format.
            }
        }
        return trimmed;
    }

    private static String normalizeNuvamaDdpiSigner(String value, String holderName) {
        if (StringUtils.isBlank(value)) return holderName;
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("(?is)Digitally\\s+Signed\\s+by:\\s*(.*?)\\s+\\.\\s*\\d+\\s+S\\s+T")
                .matcher(value);
        return matcher.find() ? matcher.group(1).replaceAll("\\s+", " ").trim()
                : StringUtils.isBlank(holderName) ? value.trim() : holderName;
    }

    private static String removeAddressComponents(String address, String... components) {
        if (StringUtils.isBlank(address)) return address;
        String cleaned = address;
        for (String component : components) {
            if (StringUtils.isBlank(component)) continue;
            String token = java.util.regex.Pattern.quote(component.trim());
            cleaned = cleaned.replaceAll("(?i)(?<![\\p{L}\\p{N}])" + token + "(?![\\p{L}\\p{N}])", " ");
        }
        return cleaned.replaceAll("[,:;]+", " ").replaceAll("\\s+", " ").trim();
    }

    private static String isClosureESignValid(JsonNode fields) {
        String signed = firstFieldText(fields, "eSignPresent");
        String eSignDate = normalizeClosureDate(firstFieldText(fields, "eSignDate"));
        String closureDate = normalizeClosureDate(firstFieldText(fields, "closureDate"));
        Long workingDayDifference = closureDateWorkingDayDifference(eSignDate, closureDate);
        boolean valid = "true".equalsIgnoreCase(signed)
                && workingDayDifference != null && workingDayDifference <= 2;
        return Boolean.toString(valid);
    }

    private static Long closureDateWorkingDayDifference(String firstDate, String secondDate) {
        if (StringUtils.isBlank(firstDate) || StringUtils.isBlank(secondDate)) return null;
        try {
            LocalDate first = LocalDate.parse(firstDate, DateTimeFormatter.BASIC_ISO_DATE);
            LocalDate second = LocalDate.parse(secondDate, DateTimeFormatter.BASIC_ISO_DATE);
            LocalDate start = first.isBefore(second) ? first : second;
            LocalDate end = first.isBefore(second) ? second : first;
            long workingDays = 0;
            for (LocalDate day = start.plusDays(1); !day.isAfter(end); day = day.plusDays(1)) {
                if (day.getDayOfWeek() != java.time.DayOfWeek.SATURDAY
                        && day.getDayOfWeek() != java.time.DayOfWeek.SUNDAY) workingDays++;
            }
            return workingDays;
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    private static String normalizeNuvamaDpId(String value) {
        if (value == null || value.isBlank()) return value;
        String trimmed = value.trim();
        return trimmed.regionMatches(true, 0, "IN", 0, 2) ? trimmed : "IN" + trimmed;
    }

    private static String firstFieldText(JsonNode fields, String fieldName) {
        JsonNode value = firstField(fields, fieldName);
        return value == null || value.asText().isBlank() ? null : value.asText().trim();
    }

    private static boolean hasTemplateOutputMapping(JsonNode fields, String fieldName) {
        for (JsonNode field : fields) {
            String role = field.path("fieldRole").asText(field.path("fieldName").asText(""));
            if (fieldName.equals(role) && StringUtils.isNotBlank(field.path("outputGroup").asText(""))) {
                return true;
            }
        }
        return false;
    }

    private static String removeLocationSuffix(String address) {
        String cleaned = address.replaceAll("(?i)\\s*(pin\\s*code\\s*:|city\\s*:|state\\s*:|country\\s*:).*", "");
        return cleaned.replaceAll("\\s+", " ").trim();
    }

    private static String stripAddressComponents(String address, String... components) {
        if (StringUtils.isBlank(address)) return address;
        String cleaned = address;
        for (String component : components) {
            if (StringUtils.isBlank(component)) continue;
            StringBuilder spacedComponent = new StringBuilder();
            for (char character : component.trim().toCharArray()) {
                if (Character.isWhitespace(character)) {
                    spacedComponent.append("\\s+");
                } else {
                    spacedComponent.append(java.util.regex.Pattern.quote(String.valueOf(character)))
                            .append("\\s*");
                }
            }
            String exactComponent = spacedComponent.toString();
            cleaned = cleaned.replaceAll("(?i)(?<![\\p{L}\\p{N}])" + exactComponent
                    + "(?![\\p{L}\\p{N}])", " ");
        }
        return cleaned.replaceAll("\\s*,\\s*", ", ")
                .replaceAll("(?:,\\s*){2,}", ", ")
                .replaceAll("^[,\\s]+|[,\\s]+$", "")
                .replaceAll("\\s+", " ").trim();
    }

    private static String removeTrailingCitySuffix(String address, String city) {
        if (StringUtils.isBlank(address) || StringUtils.isBlank(city)) return address;
        String[] cityWords = city.trim().split("\\s+");
        String cityPattern = java.util.Arrays.stream(cityWords)
                .map(java.util.regex.Pattern::quote)
                .collect(java.util.stream.Collectors.joining("\\s*"));
        String cleaned = address.replaceAll("(?iu)(?:\\s*[-–—]*\\s*" + cityPattern + "\\s*)+$", "");
        // Tabula may duplicate the first city word immediately before a
        // concatenated city suffix (for example: "GUDIVADA GUDIVADAKRISHNA").
        if (cityWords.length > 1) {
            String firstCityWord = java.util.regex.Pattern.quote(cityWords[0]);
            cleaned = cleaned.replaceAll("(?iu)\\s+" + firstCityWord + "\\s*$", "");
        }
        return cleaned.replaceAll("[\\s-]+$", "").trim();
    }

    private static JsonNode firstField(JsonNode fields, String fieldName) {
        for (JsonNode field : fields) {
            if (fieldName.equals(field.path("fieldRole").asText(field.path("fieldName").asText()))) {
                return field.path("value");
            }
        }
        return null;
    }
}




