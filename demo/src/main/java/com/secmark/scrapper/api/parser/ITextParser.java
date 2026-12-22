package com.secmark.scrapper.api.parser;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.awt.image.DataBufferInt;
import java.awt.image.WritableRaster;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

import org.apache.commons.io.FileUtils;
import com.secmark.scrapper.api.service.PdfScrapper;
import com.secmark.scrapper.api.vo.*;

import technology.tabula.ObjectExtractor;
import technology.tabula.Page;
import technology.tabula.PageIterator;
import technology.tabula.RectangularTextContainer;
import technology.tabula.Table;
import technology.tabula.extractors.BasicExtractionAlgorithm;
import technology.tabula.extractors.SpreadsheetExtractionAlgorithm;

import org.apache.commons.io.output.ByteArrayOutputStream;
import org.apache.commons.lang3.StringUtils;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;


import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.text.pdf.PdfReader;
import com.itextpdf.text.pdf.parser.PdfTextExtractor;


public class ITextParser {
    private final static Logger logger = LoggerFactory.getLogger(ITextParser.class);
    private static final Set<String> DEBUGGED_TABULA_PAGES = ConcurrentHashMap.newKeySet();
    private byte[] cachedTabulaPdfBytes;
    private final Map<String, List<? extends Table>> tabulaTablesByPage = new HashMap<>();

    public void parseAll(byte[] pdfBytes, Map<String, String> PAGE_TEXT, Map<String, String> MAIN_PAGE
            , TemplateVO template) {
        int totalNumberOfPages = this.getTotalNumberOfPages(pdfBytes);
        for (int i = 1; i <= totalNumberOfPages; i++) {
            String key = Integer.toString(i);
            String text = this.getText(i, pdfBytes);
            text = text.replace('\u00A0',' ');
            printITextDebug(i, text);
            if(i==56){
                //System.out.println(text);
            }
            if(text==null){
                System.out.println("Null text found for page "+i);
            }
            if (text.contains(template.getMainPageText())) {
                MAIN_PAGE.put(key, text);
            }
            PAGE_TEXT.put(key, text);
        }
    }

    public FieldResult parse(Field field, Rule rule, byte[] pdfBytes, Map<String, String> PAGE_TEXT) {
        String key = rule.getPageNumber();
        String text = null;
        if (PAGE_TEXT.containsKey(key)) {
            text = PAGE_TEXT.get(key);
            text = text.replace('\u00A0', ' ');
        }

        if (StringUtils.isBlank(text)) {
            return null;
        }
        FieldResult f = ParserLogic.parse(text, rule, field,true,pdfBytes);
        return f;
    }

    public FieldResult parseOCRAPI(Field field, int pageNumber, Rule rule, byte[] pdfBytes, Map<String, String> PAGE_TEXT) {
        String key = rule.getPageNumber() + pageNumber;
        String text = null;
        if (PAGE_TEXT.containsKey(key)) {
            text = PAGE_TEXT.get(key);
            text = text.replace('\u00A0', ' ');
        }
        if(field.getName().equals("proofBankAccountNumber")){
            logger.info("$$$$ Found proofs result{}");
        }
        if (StringUtils.isBlank(text)) {
            return null;
        }
        FieldResult f = ParserLogic.parse(text, rule, field,true,pdfBytes);
        return f;
    }

    public List<FieldResult> parseAny(Field field, Rule rule, byte[] pdfBytes, Map<String, String> PAGE_TEXT) {
        List<FieldResult> fieldResults = new ArrayList<>();
        int totalNumberOfPages = this.getTotalNumberOfPages(pdfBytes);
        for (int i = 1; i <= totalNumberOfPages; i++) {
            String key = Integer.toString(i);
            String text = null;
            if (PAGE_TEXT.containsKey(key)) {
                text = PAGE_TEXT.get(key);
                text = text.replace('\u00A0', ' ');
            }

            boolean eSignRule = "eSign".equals(rule.getType()) || "eSignDate".equals(rule.getType())
                    || "eSignDateTime".equals(rule.getType());
            if (StringUtils.isBlank(text) && !eSignRule) {
                continue;
            }
            if (text == null) text = "";
            String pageNumber = rule.getPageNumber();
            rule.setPageNumber(Integer.toString(i));
            FieldResult f = null;
            try {
                f = ParserLogic.parse(text, rule, field,true,pdfBytes);
            } finally {
                rule.setPageNumber(pageNumber); //revert to text "ANY"
            }

            if (f != null) {
                fieldResults.add(f);
            }
        }
        return fieldResults;
    }

    private String getText(int pageNumber, byte[] pdfInput) {
        PdfReader reader = null;
        try {
            reader = new PdfReader(pdfInput);
            try {
                String text = PdfTextExtractor.getTextFromPage(reader, pageNumber);
                text = text.replace('\u00A0', ' ');
                return text;
            } catch (ClassCastException e) {
                // Handle specifically the PdfNumber/PdfString casting issue
                logger.warn("iText could not extract text from page {} because of a font encoding issue.", pageNumber);
                return "";
            } catch (Exception e) {
                //logger.error("Error extracting text from page {}", pageNumber, e);
                return "";
            }
        } catch (Exception e) {
            //logger.error("Error while opening PDF", e);
        } finally {
            if (reader != null) {
                reader.close();
            }
        }
        return "";
    }

    //Find total number of pages in pdf
    public int getTotalNumberOfPages(byte[] pdfInput) {
        int num = 0;
        PdfReader reader = null;
        try {
            reader = new PdfReader(pdfInput);

            num = reader.getNumberOfPages();
        } catch (Exception e) {

        } finally {
            if (reader != null) {
                reader.close();
            }

        }
        return num;
    }

    /**
     * Find first and last page for proof attachments
     *
     * @param pdfInput  - PDF
     * @param PAGE_TEXT - Parsed text from IText
     * @return
     */
    public ProofInformationVO findProofInformation(byte[] pdfInput, Map<String, String> PAGE_TEXT,
                                                   TemplateVO template) {
        ProofInformationVO proofInformationVO = new ProofInformationVO();
        proofInformationVO.setEndPage(this.getTotalNumberOfPages(pdfInput));
        //atleast 20 pages are always there so to improve performance, start with 20
        int startPage = 0;
        for (int i = template.getProofInfoPageStartIndex(); i < proofInformationVO.getEndPage(); i++) {
            String key = Integer.toString(i);
            String text = PAGE_TEXT.get(key);
            if (text != null && template.getProofInfoLastPageText() != null && text.indexOf(template.getProofInfoLastPageText()) != -1) {
                startPage = i;
            }
        }
        proofInformationVO.setStartPage(startPage + 1);
        return proofInformationVO;
    }

    public byte[] getProofsPdf(byte[] pdfInput, int pageNumber) {
        ByteArrayOutputStream os = new ByteArrayOutputStream();
        try {
            InputStream is = new ByteArrayInputStream(pdfInput);
            com.itextpdf.kernel.pdf.PdfReader reader = new com.itextpdf.kernel.pdf.PdfReader(is);
            com.itextpdf.kernel.pdf.PdfWriter pdfWriter = new com.itextpdf.kernel.pdf.PdfWriter(os);
            PdfDocument pdfDoc = new PdfDocument(pdfWriter);
            PdfDocument srcDoc = new PdfDocument(reader);
            srcDoc.copyPagesTo(pageNumber, pageNumber, pdfDoc);
            srcDoc.close();
            pdfDoc.close();
        } catch (Exception e) {
            logger.error("Error while creating Proofs pages");
        }
        return os.toByteArray();
    }


    public FieldResult parsePDFforProofs(byte[] pdfBytes, int image1 , int image2) throws IOException {
        byte[] image1bytes = null;
        byte[] image2bytes  = null;
        String img1 = null;
        String img2 = null;
        FieldResult  fieldResult = new FieldResult();
        fieldResult.setFieldName("photo");
        fieldResult.setPageNumber(image2+"");
        fieldResult.setValue("Failed");
        image1bytes =this.getImageFromPDf(pdfBytes, image1);
        byte[] encoded1 = Base64.getEncoder().encode(image1bytes);
        img1 = ( new String(encoded1));

        image2bytes =this.getImageFromPDf(pdfBytes, image2);
        byte[] encoded2 = Base64.getEncoder().encode(image2bytes);
        img2 = ( new String(encoded2));


        try {

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            RestTemplate restTemplate=new RestTemplate();
            String url = System.getenv("API_PHOTO_MATCH");

            JSONObject body = new JSONObject();
            body.put("img1", img1);
            body.put("img2", img2);
            HttpEntity<String> request = new HttpEntity<String>(body.toString(), headers);
            ResponseEntity<String> response = restTemplate.exchange(url,HttpMethod.POST ,request, String.class);
            logger.info(response.toString());

            JSONObject jsonData = new JSONObject(String.valueOf(response.getBody()));
            JSONObject jsonData1;
            // Filter the return values to results and errors
            if (jsonData.has("result")) {
                jsonData1 = jsonData.getJSONObject("result");
                Double parsedText=jsonData1.getDouble("confidence") *100;

                Integer matchValue = Integer.parseInt(System.getenv("PHOTO_MATCH_SUCCESS"));
                if(parsedText.intValue() >= matchValue) {

                    fieldResult.setValue("Success");

                    return fieldResult;
                }

            }

        }catch (Exception e) {
            logger.error("Error while calling {} ",e);
        }

        return fieldResult;
    }



    public FieldResult parsePDFforSignature(byte[] pdfBytes, int pageNumber)  throws IOException {
        String img = null;
        byte[] page41  = null;
        page41 =this.getImageFromPDf(pdfBytes, pageNumber);
        byte[] encoded = Base64.getEncoder().encode(page41);
        img = ( new String(encoded));
        FieldResult  fieldResult = new FieldResult();
        fieldResult.setFieldName("physicalSignaturePage");
        fieldResult.setPageNumber(pageNumber+"");
        fieldResult.setValue("Failed");
        try {

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            RestTemplate restTemplate=new RestTemplate();
            String url = System.getenv("API_SIGN_DETECT");


            JSONObject body = new JSONObject();
            body.put("img", img);

            HttpEntity<String> request = new HttpEntity<String>(body.toString(), headers);
            ResponseEntity<String> response = restTemplate.exchange(url,HttpMethod.POST ,request, String.class);


            JSONObject jsonData = new JSONObject(String.valueOf(response.getBody()));

            // Filter the return values to results and errors
            if (jsonData.has("predictedTagName")) {

                String parsedText=jsonData.getString("predictedTagName") ;
                if(parsedText.equals("Sign")) {
                    fieldResult.setValue("Success");
                    return fieldResult;
                }
            }

        }catch (Exception e) {
            logger.error("Error while calling {} ",e);
        }
        return fieldResult;
    }



    public byte[] getImageFromPDf(byte[] pdfInput,int pageNumber) {
        ByteArrayOutputStream os=new ByteArrayOutputStream();

        try {
            InputStream is=new ByteArrayInputStream(pdfInput);

            PDDocument doc = PDDocument.load(pdfInput);

            PDFRenderer pdfRenderer = new PDFRenderer(doc);
            int dpi = 300;
            String fileExtension= "png";
            BufferedImage bImage = pdfRenderer.renderImageWithDPI(pageNumber-1, dpi, ImageType.RGB);


            ImageIO.write(bImage, fileExtension, os);
            doc.close();

            return os.toByteArray();


        } catch (Exception e) {
            logger.error("Error while creating Images");
        }
        return os.toByteArray();
    }

    public List<FieldResult> parseTableData(Field field, Rule rule, byte[] pdfBytes, Map<String, String> PAGE_TEXT) {
        List<FieldResult> fieldResults = new ArrayList<>();
        int totalNumberOfPages = this.getTotalNumberOfPages(pdfBytes);
        for (int i = 1; i <= totalNumberOfPages; i++) {
            String key = Integer.toString(i);
            String text = null;
            if (PAGE_TEXT.containsKey(key)) {
                text = PAGE_TEXT.get(key);
                text = text.replace('\u00A0', ' ');
            }

            if (StringUtils.isBlank(text)) {
                continue;
            }
            String normalizedStr1 = text.replaceAll("\\s+", " ").trim();
            String normalizedStr2 = rule.getVerifyText().replaceAll("\\s+", " ").trim();
            if(normalizedStr1.contains(normalizedStr2)){
                FieldResult f = new FieldResult();
                f.setFieldName(field.getName());
                f.setPageNumber(key);
            
                try {
                    List<? extends Table> tables = getTabulaTables(pdfBytes, i, rule.getTabulaAlgorithm());

                    Integer tableIndex = Integer.parseInt(rule.getTableIndex());
                    RectangularTextContainer content = null;
                    List<List<RectangularTextContainer>> rows = null;
                    List<RectangularTextContainer> cells = null;
                    String joinedCellText = null;
                    if(tableIndex>=0){ // Knows which table, and which row 
                        Table table = tables.get(tableIndex);
                        rows = table.getRows();
                        int rowToRemove = Integer.parseInt("5");
                        if (rowToRemove >= 0 && rowToRemove < rows.size() &&  rows.size() == 14 &&
                                field.getName().startsWith("nominee") && rule.getPageNumber().equals("33")) {
                            rows.remove(rowToRemove); // Remove the specified row
                        }

                        cells = rows.get(Integer.parseInt(rule.getRowIndex()));
                        if(Integer.parseInt(rule.getCellIndex()) == -1){
                            for (int j = 0; j < cells.size(); j++) {
                            if(cells.get(j) !=null && cells.get(j).getText()!=null &&cells.get(j).getText().contains(rule.getHintText())){
                                content = cells.get(j);
                                break;
                            }
                            }
                        } else {
                            if (rule.getCellIndexEnd() != null) {
                                int startCell = Integer.parseInt(rule.getCellIndex());
                                int endCell = Integer.parseInt(rule.getCellIndexEnd());
                                StringBuilder joined = new StringBuilder();
                                for (int cellIndex = startCell; cellIndex <= endCell && cellIndex < cells.size(); cellIndex++) {
                                    RectangularTextContainer rangeCell = cells.get(cellIndex);
                                    if (rangeCell != null && rangeCell.getText() != null) {
                                        joined.append(rangeCell.getText().trim());
                                    }
                                }
                                joinedCellText = joined.toString();
                            } else {
                                content = cells.get(Integer.parseInt(rule.getCellIndex()));
                            }
                        }
                    } else {        //Does not knows which table, and which row, hence need to find
                        searchTables:
                        for (Table table : tables) {
                            List<List<RectangularTextContainer>> rowsList = table.getRows();
                            for (List<RectangularTextContainer> cellList : rowsList) {
                                for (int hintCellIndex = 0; hintCellIndex < cellList.size(); hintCellIndex++) {
                                    RectangularTextContainer rectContainer = cellList.get(hintCellIndex);
                                    if (rectContainer != null && rectContainer.getText() != null
                                            && rule.getHintText() != null
                                            && rectContainer.getText().toLowerCase(Locale.ROOT)
                                            .contains(rule.getHintText().toLowerCase(Locale.ROOT))) {
                                        Integer cellIdx = Integer.parseInt(rule.getCellIndex());
                                        int targetCellIndex = cellIdx;
                                        if (cellIdx == -2) {
                                            // Extract from the cell containing the hint itself.
                                            targetCellIndex = hintCellIndex;
                                        } else if (cellIdx == -1) {
                                            targetCellIndex = -1;
                                            for (int candidate = hintCellIndex + 1;
                                                    candidate < cellList.size(); candidate++) {
                                                RectangularTextContainer candidateCell = cellList.get(candidate);
                                                if (candidateCell != null && candidateCell.getText() != null
                                                        && !candidateCell.getText().isBlank()) {
                                                    targetCellIndex = candidate;
                                                    break;
                                                }
                                            }
                                        }
                                        if (targetCellIndex >= 0 && targetCellIndex < cellList.size()) {
                                            rows = rowsList;
                                            cells = cellList;
                                            content = cells.get(targetCellIndex);
                                            break searchTables;
                                        }
                                    }
                                }
                            }
                        }
                    }

                    String contentText = "";
                    if (joinedCellText != null) {
                        contentText = joinedCellText;
                    } else if(content != null){
                        contentText = content.getText();
                        if (!"true".equalsIgnoreCase(rule.getPreserveCellLines())) {
                            contentText = contentText.replace("\r", "");
                        }
                    }

                    if(contentText!=null){

                        if(rule.getRemoveChars()!=null) {
                            contentText=contentText.replaceAll(rule.getRemoveChars(), "");
                        }

                        if(rule.getRemovePreceedingChars()!=null) {
                            contentText=contentText.replaceAll(rule.getRemovePreceedingChars(), "");
                        }

                        if(!StringUtils.isBlank(rule.getMatches())) {
                            String regex = rule.getMatches();
                            // Compile the ReGex
                            Pattern p = Pattern.compile(regex);
                            // Pattern class contains matcher() method
                            // to find matching between given
                            // PAN Card number using regular expression.
                            Matcher m = p.matcher(contentText);
                        }
                        if(rule.getExtractRegexText() != null) {
                            contentText = extractTextByRegex(rule.getExtractRegexText(), contentText, field.getName());
                        }


                        if (field.getName().contains("Birth") && !contentText.isEmpty()) {
                            String inputDate = contentText.trim().replace("-", "/");

                            // Possible patterns
                            List<String> patterns = Arrays.asList(
                                    "dd/MM/yyyy",
                                    "yyyy/MM/dd",
                                    "MM/dd/yyyy"
                            );

                            LocalDate date = null;

                            for (String pattern : patterns) {
                                try {
                                    DateTimeFormatter inputFormatter = DateTimeFormatter.ofPattern(pattern);
                                    date = LocalDate.parse(inputDate, inputFormatter);
                                    break; // ✅ stop if parsing works
                                } catch (DateTimeParseException ignored) {}
                            }

                            if (date != null) {
                                DateTimeFormatter outputFormatter = DateTimeFormatter.ofPattern("yyyyMMdd");
                                contentText = date.format(outputFormatter);
                            } else {
                                System.out.println("❌ Unsupported date format: " + inputDate);
                            }
                        }

                    }

                    f.setValue(contentText);
                }
                catch (IndexOutOfBoundsException e){
                    System.out.println();
                }
                catch (Exception e) {
                    e.printStackTrace();
                }

                if (f != null) {
                    fieldResults.add(f);
                }
            }
        }

        return fieldResults;
    }

    private synchronized List<? extends Table> getTabulaTables(byte[] pdfBytes, int pageNumber,
                                                               String requestedAlgorithm) throws IOException {
        if (cachedTabulaPdfBytes != pdfBytes) {
            cachedTabulaPdfBytes = pdfBytes;
            tabulaTablesByPage.clear();
        }
        String algorithm = requestedAlgorithm == null || requestedAlgorithm.isBlank()
                ? "spreadsheet" : requestedAlgorithm.toLowerCase();
        String cacheKey = algorithm + ":" + pageNumber;
        List<? extends Table> cachedTables = tabulaTablesByPage.get(cacheKey);
        if (cachedTables != null) {
            return cachedTables;
        }

        List<? extends Table> tables;
        try (PDDocument document = PDDocument.load(new ByteArrayInputStream(pdfBytes))) {
            ObjectExtractor extractor = new ObjectExtractor(document);
            Page page = extractor.extract(pageNumber);
            if ("basic".equals(algorithm)) {
                tables = new BasicExtractionAlgorithm().extract(page);
            } else {
                tables = new SpreadsheetExtractionAlgorithm().extract(page);
            }
        }
        tabulaTablesByPage.put(cacheKey, tables);
        printTabulaDebug(pdfBytes, pageNumber, tables);
        return tables;
    }

    /** Finds IFSC-shaped values anywhere in Tabula's page 1 tables, independent of row layout. */
    public List<String> extractIfscCodes(byte[] pdfBytes, int pageNumber) throws IOException {
        Set<String> codes = new LinkedHashSet<>();
        Pattern ifscPattern = Pattern.compile("(?i)[A-Z]{4}0[A-Z0-9]{6}");
        for (Table table : getTabulaTables(pdfBytes, pageNumber, "basic")) {
            for (List<RectangularTextContainer> row : table.getRows()) {
                for (RectangularTextContainer cell : row) {
                    if (cell == null || cell.getText() == null) continue;
                    String normalized = cell.getText().replaceAll("\\s+", "");
                    Matcher matcher = ifscPattern.matcher(normalized);
                    while (matcher.find()) {
                        codes.add(matcher.group().toUpperCase(Locale.ROOT));
                    }
                }
            }
        }
        return new ArrayList<>(codes);
    }

    /**
     * Prints Tabula's table structure in the legacy diagnostic format when explicitly enabled
     * with -Dtabula.debug=true. The dump can contain account data, so it is disabled by default.
     */
    private void printTabulaDebug(byte[] pdfBytes, int pageNumber, List<? extends Table> tables) {
        String debugSetting = System.getProperty("tabula.debug", System.getenv("TABULA_DEBUG"));
        if (!isDebugPage(pageNumber)) return;
        String documentPageKey = System.identityHashCode(pdfBytes) + ":" + pageNumber;
        if (!Boolean.parseBoolean(debugSetting) || !DEBUGGED_TABULA_PAGES.add(documentPageKey)) {
            return;
        }

        System.out.println("TABULA DEBUG - page " + pageNumber + " - tables found: " + tables.size());
        int tableNumber = 0;
        for (Table table : tables) {
            System.out.println("TABULA DEBUG - TABLE NO --- " + tableNumber++);
            List<List<RectangularTextContainer>> rows = table.getRows();
            for (int rowNumber = 0; rowNumber < rows.size(); rowNumber++) {
                StringBuilder rowOutput = new StringBuilder("TABULA DEBUG - ROW ")
                        .append(rowNumber).append(" --- ");
                for (RectangularTextContainer cell : rows.get(rowNumber)) {
                    if (cell != null && cell.getText() != null) {
                        rowOutput.append(cell.getText().replace("\r", " ").replace("\n", " "));
                    }
                    rowOutput.append('|');
                }
                System.out.println(rowOutput);
            }
        }
    }

    /** Prints iText-extracted text when -Ditext.debug=true; page 0 means every page. */
    private void printITextDebug(int pageNumber, String text) {
        if (!Boolean.parseBoolean(System.getProperty("itext.debug", System.getenv("ITEXT_DEBUG")))
                || !isDebugPage(pageNumber)) return;
        System.out.println("ITEXT DEBUG - page " + pageNumber + " ---");
        System.out.println(text);
    }

    private boolean isDebugPage(int pageNumber) {
        String configuredPage = System.getProperty("parser.debug.page", "0");
        try {
            int page = Integer.parseInt(configuredPage);
            return page == 0 || page == pageNumber;
        } catch (NumberFormatException ignored) {
            return true;
        }
    }

    private static String extractTextByRegex(String extractRegexText, String line, String fieldName) {
		Pattern pattern = Pattern.compile(extractRegexText);
		Matcher matcher = pattern.matcher(line);
        if (!matcher.find()) {
            return "";
        }
        int group = fieldName.equalsIgnoreCase("mobileNumber") && matcher.groupCount() >= 2
                ? 2
                : matcher.groupCount() >= 1 ? 1 : 0;
        return matcher.group(group).trim();
	}

}
