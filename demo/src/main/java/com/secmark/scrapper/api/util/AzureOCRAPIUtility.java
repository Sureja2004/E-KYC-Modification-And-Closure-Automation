package com.secmark.scrapper.api.util;

import org.apache.commons.io.IOUtils;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

public class AzureOCRAPIUtility {

    private static RestTemplate restTemplate = new RestTemplate();

    public static String ocrApi(byte[] pdfBytes, String pageNumber) {
        PDDocument pdDocument = null;
        String ocrResult = null;
        PDDocument pdf = null;
        PDDocument pdDocument1 = null;
        try {
            pdf = PDDocument.load( pdfBytes );
            pdDocument1 = new PDDocument();
            pdDocument1.addPage(pdf.getPage(Integer.parseInt(pageNumber)-1));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            pdDocument1.save(out);
            byte[] imageByteArray = out.toByteArray();
            String encodedPage = Base64.getEncoder().encodeToString(imageByteArray);
            HttpHeaders headers = new HttpHeaders();
            headers.set(HttpHeaders.CONTENT_TYPE, "application/json");
            Map<String, String> payload = new HashMap<>();
            payload.put("content", encodedPage);
            HttpEntity<Map> request = new HttpEntity<>(payload, headers);
            ResponseEntity<String> responseEntity = restTemplate.postForEntity("https://ocrapplications.azurewebsites.net/api/ocrread", request, String.class);
            ocrResult = responseEntity.getBody();
        } catch (IOException e) {
            e.printStackTrace();
        } finally {
            try {
                if (pdf != null) {
                    pdf.close();
                }
                if (pdDocument1 != null) {
                    pdDocument1.close();
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        return ocrResult;
    }

}
