package com.secmark.scrapper.api.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.xml.parsers.ParserConfigurationException;

import com.secmark.scrapper.api.parser.ParserLogic;
import com.secmark.scrapper.api.parser.Tees4JParser;
import com.secmark.scrapper.api.parser.TikaParser;
import com.secmark.scrapper.api.util.AzureOCRAPIUtility;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.w3c.dom.Attr;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import com.secmark.scrapper.api.parser.ITextParser;

import com.secmark.scrapper.api.util.EngineTypeEnum;
import com.secmark.scrapper.api.util.OcrApiUtility;
import com.secmark.scrapper.api.vo.Field;
import com.secmark.scrapper.api.vo.FieldResult;
import com.secmark.scrapper.api.vo.KycProcessStatusVO;
import com.secmark.scrapper.api.vo.PdfScrapperResult;
import com.secmark.scrapper.api.vo.ProofInformationVO;
import com.secmark.scrapper.api.vo.Rule;
import com.secmark.scrapper.api.vo.TemplateVO;

@Service
public class PdfScrapper {

    private final Logger logger = LoggerFactory.getLogger(this.getClass());

    private TemplateFinder tf = new TemplateFinder();

    private RestTemplate restTemplate = new RestTemplate();

    private ITextParser iTextParser = new ITextParser();
    private PdfSignatureInfo pdfSignatureInfo=new PdfSignatureInfo();

    private PdfExtraFieldReader pdfExtraFieldReader = new PdfExtraFieldReader();

    private ProofService proofService = new ProofService();
    private boolean kraVerified=false;
    private boolean pennyDrop=false;

    private Tees4JParser tees4jParser=new Tees4JParser();
    private TikaParser tikaParser=new TikaParser();

    private static final String ANY = "ANY";

    private static final String FIRSTOCCURRNECE = "FIRSTOCCURRNECE";
    private static final String MAIN_PAGE_STR = "MAIN_PAGE";
    private Map<String, List<Field>> templateFields = new HashMap<>();

    /**
     * Scrap the Pdf and fild all the fields and its corresponding values.
     * template.xml in resources folder contains all the fields and their rules.
     * This method uses Itext parser, Tika parser and Teesract to find as many
     * fields and their values as possible
     *
     * @param pdfBytes - PDF
     * @throws ParserConfigurationException
     * @throws SAXException
     * @throws IOException
     */
    public PdfScrapperResult scrap(byte[] pdfBytes, final String fileName) throws ParserConfigurationException, SAXException, IOException {
        return scrap(pdfBytes, fileName, true);
    }

    /** Runs extraction for a local sample without querying the processed-file API. */
    public PdfScrapperResult scrapLocal(byte[] pdfBytes, final String fileName) throws ParserConfigurationException, SAXException, IOException {
        return scrap(pdfBytes, fileName, false);
    }

    private PdfScrapperResult scrap(byte[] pdfBytes, final String fileName, boolean checkProcessedStatus) throws ParserConfigurationException, SAXException, IOException {
        Date start = new Date();
        //logger.info("Started scrapping: Version function-app-1.0 {} ", start);
        PdfScrapperResult pdfScrapperResult = new PdfScrapperResult();
        //check if the file is already processed
        if (checkProcessedStatus && !StringUtils.isBlank(fileName) && !this.proceed(fileName)) {
            throw new DuplicateFoundException();
        }

        long startmilliseconds = start.getTime();

        pdfScrapperResult.setStartDate(new Date());
        TemplateVO template = tf.findTemplate(pdfBytes);
        if (template == null || template.getTemplate() == null) {
            throw new IOException("No matching template found for PDF " + fileName);
        }

        if (Boolean.getBoolean("parser.debug")) {
            System.out.println("template = " + template);
            System.out.println("template node = " + template.getTemplate());
            System.out.println("template name = " + template.getTemplateName());
        }

        NodeList fields = template.getTemplate().getChildNodes();
        pdfScrapperResult.setTemplateName(template.getTemplateName());
        Map<String, String> PAGE_TEXT = new HashMap<String, String>();
        Map<String, String> MAIN_PAGE = new HashMap<String, String>();
        List<FieldResult> results = new ArrayList<FieldResult>();
        iTextParser.parseAll(pdfBytes, PAGE_TEXT, MAIN_PAGE, template);
        List<Field> allFields = getAllFields(template, fields);
        if (Boolean.getBoolean("parser.debug")) {
            System.out.println("TOTAL FIELDS = " + allFields.size());
        }
        
        if (!templateFields.containsKey(template.getTemplateName())) {
            templateFields.put(template.getTemplateName(), allFields);
        }

        List<Field> fieldsToBeFound = templateFields.get(template.getTemplateName());

        ProofInformationVO proofInformation = iTextParser.findProofInformation(pdfBytes, PAGE_TEXT,
                template);
        //logger.info("Found proofs {}", proofInformation.toString());

        fieldsToBeFound.stream().forEach(f -> {

            this.findFieldValue(f, pdfBytes, PAGE_TEXT, MAIN_PAGE, results, proofInformation, template);

        });


       //logger.info("Starting matchProofs");
        this.proofService.matchProofs(results, PAGE_TEXT, proofInformation);
        //logger.info("Ended scrapping {} ", new Date());

        pdfScrapperResult.setFieldResults(results);

        this.pdfExtraFieldReader.getEzxtraFields(pdfBytes, pdfScrapperResult,PAGE_TEXT);
        if(!pdfScrapperResult.isKraVerified())
            pdfScrapperResult.setKraVerified(this.kraVerified);
        pdfScrapperResult.setPennyDrop(this.pennyDrop);

        if(pdfScrapperResult.getPhysicalSignaturePage() != 0)
        {

            FieldResult fieldSign = iTextParser.parsePDFforSignature(pdfBytes, pdfScrapperResult.getPhysicalSignaturePage());
            pdfScrapperResult.getFieldResults().add(fieldSign);


        }
        FieldResult field = new FieldResult();
        field.setFieldName("photo");
        field.setPageNumber(pdfScrapperResult.getPhotoPageNumber()+"");
        field.setValue("Failed");
        if (pdfScrapperResult.getPhotoPageNumber() != 0) {

            if (pdfScrapperResult.getPanCardPageNumber() != 0) {

                field = iTextParser.parsePDFforProofs(pdfBytes, pdfScrapperResult.getPanCardPageNumber(),
                        pdfScrapperResult.getPhotoPageNumber());

                if(field.getValue().equals("Success")) {
                    pdfScrapperResult.getFieldResults().add(field);
                }else {
                    if (pdfScrapperResult.getAdharCardPageNumber() != 0) {
                        field = iTextParser.parsePDFforProofs(pdfBytes, pdfScrapperResult.getAdharCardPageNumber(),
                                pdfScrapperResult.getPhotoPageNumber());
                    }
                }

            }else {
                if (pdfScrapperResult.getAdharCardPageNumber() != 0) {
                    field = iTextParser.parsePDFforProofs(pdfBytes, pdfScrapperResult.getAdharCardPageNumber(),
                            pdfScrapperResult.getPhotoPageNumber());
                    if(field.getValue().equals("Success")) {
                    }

                }
            }



        }


        pdfScrapperResult.getFieldResults().add(field);
        Date end = new Date();
        pdfScrapperResult.setEndDate(end);
        startmilliseconds = end.getTime() - startmilliseconds;
        pdfScrapperResult.setProcessingTime(startmilliseconds);


        return pdfScrapperResult;
    }

    /**
     * Method to get all fields from template.
     *
     * @param template
     * @param fields
     * @return
     */
    private List<Field> getAllFields(TemplateVO template, NodeList fields) {
        List<Field> allFields = templateFields.containsKey(template.getTemplateName()) ?
                templateFields.get(template.getTemplateName()) : new ArrayList<>();
        for (int i = 0; i < fields.getLength(); i++) {
            Node field = fields.item(i);
            if (field.getNodeType() == Node.ELEMENT_NODE) {
                Field fieldObj = this.findField(field);
                if (!templateFields.containsKey(template.getTemplateName())) {
                    allFields.add(fieldObj);
                }
            }
        }
        return allFields;
    }

    private boolean proceed(String filename) {
        try {
            String fooResourceUrl
                    = "https://secmark.azurewebsites.net/secmark-api/api/v1/kycprocessstatus?dpIn=";
            ResponseEntity<KycProcessStatusVO> response
                    = restTemplate.getForEntity(fooResourceUrl + filename, KycProcessStatusVO.class);
            KycProcessStatusVO kycProcessStatusVO = response.getBody();
            return "N".equalsIgnoreCase(kycProcessStatusVO.getIsProcessed());
        } catch (Exception e) {
            return true;
        }
    }

    /**
     * Actual scrapping logic for each field begins here. Every rule for a field is
     * parsed
     *
     * @param field     - Field to be found
     * @param pdfBytes  - pdf
     * @param PAGE_TEXT Map to store page and its string
     * @param template
     */
    private void findFieldValue(Field field, byte[] pdfBytes, Map<String, String> PAGE_TEXT, Map<String, String> MAIN_PAGE,
                                List<FieldResult> results, ProofInformationVO proofInformation, TemplateVO template) {
        if ("derived".equalsIgnoreCase(field.getEngine())) {
            FieldResult derived = deriveFieldValue(field, results);
            if (derived != null) results.add(derived);
            return;
        }
        try {
            field.getRules().forEach(rule -> {

                try {
                    int firstNewResult = results.size();
                    switch (field.getEngine()) {
                        case "itext":
                            findFieldValueWithItext(field, pdfBytes, PAGE_TEXT, MAIN_PAGE, results, rule, template);
                            break;
                        case "tika":
                            findFieldValueWithTika(field, pdfBytes, PAGE_TEXT, results, rule);
                            break;
                        case "ocrApi":
                            findProofInfoWithOCRAPI(field, pdfBytes, PAGE_TEXT, results, proofInformation, rule);
                            break;

                        case "teesract":
                            findFieldValueWithTEES4J(field, pdfBytes, PAGE_TEXT, MAIN_PAGE, results, rule);
                            break;
                        case "azuerocr":
                            findFieldValueWithAzureOcr(field, pdfBytes, PAGE_TEXT, MAIN_PAGE, results, rule);
                            break;
                        case "ocrApiFullPage":

                            findFieldValueWithOcrAPiFullPage(field, pdfBytes, PAGE_TEXT, MAIN_PAGE, results, rule);
                            break;
                        case "AzureOcrFullPage":
                            findFieldValueWithAzureOcrFullPage(field, pdfBytes, PAGE_TEXT, MAIN_PAGE, results, rule);
                            break;
                        case "eSignature":

                            findESignatureValue(field, pdfBytes, PAGE_TEXT, MAIN_PAGE, results, rule);
                            break;
                        case "tabula":
                            findFieldValueWithTabula(field, pdfBytes, PAGE_TEXT, MAIN_PAGE, results, rule, template);
                            break;

                    }
                    for (int i = firstNewResult; i < results.size(); i++) {
                        FieldResult result = results.get(i);
                        result.setFieldRole(field.getFieldRole());
                        result.setOutputGroup(field.getOutputGroup());
                        result.setOutputField(field.getOutputField());
                        result.setOutputName(field.getOutputName());
                        result.setOutputEnabled(field.isOutputEnabled());
                        result.setOutputTransform(field.getOutputTransform());
                        result.setFallbackValueField(field.getFallbackValueField());
                        result.setFallbackPages(field.getFallbackPages());
                        result.setExtractionType(rule.getType());
                        String pageIndexedName = pageIndexedESignName(field, rule, result);
                        if (pageIndexedName != null) result.setFieldName(pageIndexedName);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private FieldResult deriveFieldValue(Field field, List<FieldResult> parsedFields) {
        if (StringUtils.isBlank(field.getSourceFields())) return null;
        List<String> values = new ArrayList<>();
        String pageNumber = "1";
        for (String sourceName : field.getSourceFields().split(",")) {
            String source = sourceName.trim();
            if (source.isEmpty()) return null;
            FieldResult matched = null;
            for (FieldResult candidate : parsedFields) {
                if (source.equals(candidate.getFieldRole()) || source.equals(candidate.getFieldName())) {
                    matched = candidate;
                    break;
                }
            }
            if (matched == null || StringUtils.isBlank(matched.getValue())) return null;
            values.add(matched.getValue().trim());
            pageNumber = matched.getPageNumber() == null ? pageNumber : matched.getPageNumber();
        }

        String value;
        String operation = StringUtils.defaultIfBlank(field.getOperation(), "concat");
        if ("concat".equalsIgnoreCase(operation)) {
            value = String.join(field.getSeparator() == null ? "" : field.getSeparator(), values);
        } else if ("copy".equalsIgnoreCase(operation) || "firstNonBlank".equalsIgnoreCase(operation)) {
            value = values.get(0);
        } else {
            logger.warn("Unsupported derived field operation '{}' for field {}", operation, field.getName());
            return null;
        }

        FieldResult result = new FieldResult();
        result.setFieldName(field.getName());
        result.setFieldRole(field.getFieldRole());
        result.setValue(value);
        result.setPageNumber(pageNumber);
        result.setEngine(field.getEngine());
        result.setOutputGroup(field.getOutputGroup());
        result.setOutputField(field.getOutputField());
        result.setOutputName(field.getOutputName());
        result.setOutputEnabled(field.isOutputEnabled());
        result.setOutputTransform(field.getOutputTransform());
        result.setFallbackValueField(field.getFallbackValueField());
        result.setFallbackPages(field.getFallbackPages());
        return result;
    }

    private static String pageIndexedESignName(Field field, Rule rule, FieldResult result) {
        if (!isESignatureRule(rule) || StringUtils.isBlank(result.getPageNumber())) return null;
        try {
            int page = Integer.parseInt(result.getPageNumber().trim());
            if (page < 1) return null;
            String configuredName = field.getOutputName();
            if (StringUtils.isNotBlank(configuredName)) {
                return configuredName.contains("{page}")
                        ? configuredName.replace("{page}", Integer.toString(page))
                        : configuredName;
            }
            String base = "eSign".equals(rule.getType()) ? "esignName" : "esignDate";
            return base + page;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private void findESignatureValue(Field field, byte[] pdfBytes, Map<String, String> page_text, Map<String, String> main_page, List<FieldResult> results, Rule rule) {

        try {
            String value=this.pdfSignatureInfo.findESignatureValue(pdfBytes,Integer.parseInt(rule.getPageNumber()));
            if(!StringUtils.isBlank(value)){
                FieldResult fr=new FieldResult();
                fr.setFieldName(field.getName());
                fr.setValue(value);
                fr.setPageNumber(rule.getPageNumber());
                results.add(fr);
            }
        }catch (Exception e){
            e.printStackTrace();
        }


    }

    private void findFieldValueWithOcrAPiFullPage(Field field, byte[] pdfBytes, Map<String, String> page_text, Map<String, String> main_page, List<FieldResult> results, Rule rule) {

        int totalNumberOfPages =iTextParser.getTotalNumberOfPages(pdfBytes);
        String text = null;
        String pageNumber=null;

        for(Rule r:field.getRules()) {
            for (int i = 1; i <= totalNumberOfPages; i++) {

                String key = Integer.toString(i);

                if (page_text.containsKey(key)) {
                    text = page_text.get(key);
                }

                if(text!=null && text.contains(r.getVerifyText())){
                    pageNumber=key;
                    break;
                }

            }

            if(!StringUtils.isBlank(pageNumber)){
                String output=null;

                byte[] proofsPdf = iTextParser.getProofsPdf(pdfBytes, Integer.parseInt(pageNumber));
                output= OcrApiUtility.ocrApi(proofsPdf);

                if(output.indexOf(rule.getTextOne())!=-1){
                    if(field.getName().equals("pennyDrop") || field.getName().equals("kraVerified")) {
                        FieldResult fr=new FieldResult();
                        fr.setFieldName(field.getName());
                        fr.setValue("true");

                        fr.setPageNumber(pageNumber);
                        if(field.getName().equals("kraVerified")){
                            this.kraVerified=true;
                        }
                        if(field.getName().equals("pennyDrop")){
                            this.pennyDrop=true;
                        }
                        results.add(fr);
                    }else{

                        FieldResult fr = ParserLogic.parse(output, rule, field,false,pdfBytes);
                        if(fr!=null){
                            fr.setPageNumber(pageNumber);
                            results.add(fr);
                        }

                    }
                }

            }

        }
    }


    private void findFieldValueWithAzureOcrFullPage(Field field, byte[] pdfBytes, Map<String, String> page_text, Map<String, String> main_page, List<FieldResult> results, Rule rule) {

        int totalNumberOfPages =iTextParser.getTotalNumberOfPages(pdfBytes);
        String text = null;
        String pageNumber=null;

        for(Rule r:field.getRules()) {
            for (int i = 1; i <= totalNumberOfPages; i++) {

                String key = Integer.toString(i);

                if (page_text.containsKey(key)) {
                    text = page_text.get(key);
                }

                if(text!=null && text.contains(r.getVerifyText())){
                    pageNumber=key;
                    break;
                }

            }

            if(!StringUtils.isBlank(pageNumber)){
                String output=null;
                output= AzureOCRAPIUtility.ocrApi(pdfBytes,pageNumber);

                if(output.indexOf(rule.getTextOne())!=-1){
                    if(field.getName().equals("pennyDrop") || field.getName().equals("kraVerified")) {
                        FieldResult fr=new FieldResult();
                        fr.setFieldName(field.getName());
                        fr.setValue("true");
                        fr.setPageNumber(pageNumber);
                        if(field.getName().equals("kraVerified")){
                            this.kraVerified=true;
                        }
                        if(field.getName().equals("pennyDrop")){
                            this.pennyDrop=true;
                        }
                        results.add(fr);
                    }else{

                        FieldResult fr = ParserLogic.parse(output, rule, field,false,pdfBytes);
                        fr.setPageNumber(pageNumber);
                        results.add(fr);
                    }
                }

            }

        }


    }

    private void findFieldValueWithAzureOcr(Field field, byte[] pdfBytes, Map<String, String> page_text, Map<String, String> main_page, List<FieldResult> results, Rule rule) {
        FieldResult f;
        String pageNumberKey = "AzureOCR" + rule.getPageNumber();
        if(!page_text.containsKey(pageNumberKey)) {
            String result = AzureOCRAPIUtility.ocrApi(pdfBytes, rule.getPageNumber());
            page_text.put(pageNumberKey, result);
        }
        String text = page_text.get(pageNumberKey);

        FieldResult fieldResult = ParserLogic.parse(text, rule, field,true, pdfBytes);
        if(field.getFieldType().equals("CHECKBOX")) {
            if(fieldResult!=null && fieldResult.getValue() != null && fieldResult.getValue().contains("✔")) {
                fieldResult.setValue(rule.getFieldValueToUse());
                results.add(fieldResult);
            }
        }
    }

    /**
     * Method to find field value with TEES4J.
     *
     * @param field
     * @param pdfBytes
     * @param PAGE_TEXT
     * @param MAIN_PAGE
     * @param results
     * @param rule
     */
    private void findFieldValueWithTEES4J(Field field, byte[] pdfBytes, Map<String, String> PAGE_TEXT,
                                          Map<String, String> MAIN_PAGE, List<FieldResult> results, Rule rule) {
        FieldResult f;
        if (rule.getPageNumber().equals(MAIN_PAGE_STR)) {
            Set<String> keys = MAIN_PAGE.keySet();
            for (String key : keys) {
                String pageNumber = rule.getPageNumber();
                try {
                    rule.setPageNumber(key); // all the Main page should be parsed
                    f = tees4jParser.parse(field, rule, pdfBytes, PAGE_TEXT);
                    if (f != null) {
                        results.add(f);
                    }
                } finally {
                    rule.setPageNumber(pageNumber);
                }
            }
        } else {
            f = tees4jParser.parse(field, rule, pdfBytes, PAGE_TEXT);
            if (f != null) {
                results.add(f);
            }
        }
    }

    /**
     * Find proof information with OCR API.
     *
     * @param field
     * @param pdfBytes
     * @param PAGE_TEXT
     * @param results
     * @param proofInformation
     * @param rule
     */
    private void findProofInfoWithOCRAPI(Field field, byte[] pdfBytes, Map<String, String> PAGE_TEXT,
                                         List<FieldResult> results, ProofInformationVO proofInformation, Rule rule) {
        for (int i = proofInformation.getStartPage(); i <= proofInformation.getEndPage(); i++) {
            byte[] proofsPdf = iTextParser.getProofsPdf(pdfBytes, i);
            if (!PAGE_TEXT.containsKey(rule.getPageNumber() + i)) {
                String result = OcrApiUtility.ocrApi(proofsPdf);
                PAGE_TEXT.put(rule.getPageNumber() + i, result);

            }

            FieldResult f = iTextParser.parseOCRAPI(field, i, rule, pdfBytes, PAGE_TEXT);

            if (f != null) {
                f.setPageNumber(Integer.toString(i));
                results.add(f);
            }
        }
    }

    /**
     * Method to find field value with Tika Engine.
     *
     * @param field
     * @param pdfBytes
     * @param PAGE_TEXT
     * @param results
     * @param rule
     */
    private void findFieldValueWithTika(Field field, byte[] pdfBytes, Map<String, String> PAGE_TEXT,
                                        List<FieldResult> results, Rule rule) {
        FieldResult f = tikaParser.parse(field, rule, pdfBytes, PAGE_TEXT);
        if (f != null) {
            results.add(f);
        }
    }

    /**
     * Method to find field value with Itext engine.
     *
     * @param field
     * @param pdfBytes
     * @param PAGE_TEXT
     * @param MAIN_PAGE
     * @param results
     * @param rule
     * @param template
     */
    private void findFieldValueWithItext(Field field, byte[] pdfBytes, Map<String, String> PAGE_TEXT,
                                         Map<String, String> MAIN_PAGE, List<FieldResult> results, Rule rule, TemplateVO template) {
        if (ANY.equals(rule.getPageNumber())) {
            List<FieldResult> fieldResults = isESignatureRule(rule)
                    ? iTextParser.parseAny(field, rule, pdfBytes, PAGE_TEXT)
                    : template.getMainPageText().equals(rule.getVerifyText())
                    ? iTextParser.parseAny(field, rule, pdfBytes, MAIN_PAGE)
                    : iTextParser.parseAny(field, rule, pdfBytes, PAGE_TEXT);
            for (FieldResult fr : fieldResults) {
                results.add(fr);
            }
        }else if (FIRSTOCCURRNECE.equals(rule.getPageNumber())){
            List<FieldResult> fieldResults = template.getMainPageText().equals(rule.getVerifyText())
                    ? iTextParser.parseAny(field, rule, pdfBytes, MAIN_PAGE) : iTextParser.parseAny(field, rule, pdfBytes, PAGE_TEXT);
            for (FieldResult fr : fieldResults) {
                if(fr.getValue() != null){
                    results.add(fr);
                    return;
                }
            }
        }
        else {

           
                FieldResult f = template.getMainPageText().equals(rule.getVerifyText())
                        ? iTextParser.parse(field, rule, pdfBytes, MAIN_PAGE) : iTextParser.parse(field, rule, pdfBytes, PAGE_TEXT);
                if (f != null && !StringUtils.isBlank(f.getValue())) {
                    if(field.getName().equals("kraVerified")){
                        this.kraVerified=true;
                    }
                    if(field.getName().equals("pennyDropVerified")){
                        this.pennyDrop=true;
                    }
                    if(field.getName().equals("bankAccountName")){
                        f.setValue(f.getValue()!=null ? f.getValue().replaceAll("\t", " ").replaceAll("\n", "") : f.getValue());
                    }
                    if(field.getName().equals("correspondanceAddress")){
                        f.setValue(f.getValue()!=null ? f.getValue().replaceAll("Line\\s?[123]", "").trim() : null);
                        f.setValue(f.getValue()!=null ? f.getValue().replaceAll("Line[123]", "").trim() : null);
                        f.setValue(f.getValue()!=null ? f.getValue().replaceAll("1.Address", "") : null);
                    }
                    results.add(f);
                }
            
        }

          
    }

    private static boolean isESignatureRule(Rule rule) {
        return "eSign".equals(rule.getType()) || "eSignDate".equals(rule.getType())
                || "eSignDateTime".equals(rule.getType());
    }

    private void findFieldValueWithTabula(Field field, byte[] pdfBytes, Map<String, String> PAGE_TEXT,
                                         Map<String, String> MAIN_PAGE, List<FieldResult> results, Rule rule, TemplateVO template) {
            List<FieldResult> fieldResults =  iTextParser.parseTableData(field, rule, pdfBytes, PAGE_TEXT);
            for (FieldResult fr : fieldResults) {
                if(StringUtils.isNotBlank(fr.getValue())){
                    results.add(fr);
                    return;
                }
            }

    }

    /**
     * Method to find all the fields from template
     *
     * @param element field element
     * @return Field object
     */
    private Field findField(Node element) {
        Field field = new Field(element.getAttributes());

        Node rules = null;
        for (int i = 0; i < element.getChildNodes().getLength(); i++) {
            Node child = element.getChildNodes().item(i);
            if (child.getNodeType() == Node.ELEMENT_NODE
                    && "rules".equals(child.getNodeName())) {
                rules = child;
                break;
            }
        }

        // Derived/template-only fields may not need extraction rules. Keep them in
        // the field list so the configured engine can derive their values later.
        if (rules == null) return field;

        NodeList ruleList = rules.getChildNodes();
        for (int i = 0; i < ruleList.getLength(); i++) {
            Node ruleNode = ruleList.item(i);
            if (ruleNode.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            Rule rule = new Rule(ruleNode.getAttributes());
            field.getRules().add(rule);
        }
        return field;
    }

}
