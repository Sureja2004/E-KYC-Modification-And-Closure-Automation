package com.secmark.scrapper.api.util;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import com.amazonaws.services.lambda.runtime.LambdaLogger;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

public class AWSOCRAPIUtility {

    private static RestTemplate restTemplate = new RestTemplate();

    public static String ocrApi(LambdaLogger logger, byte[] pdfBytes, String pageNumber) {
        PDDocument pdDocument = null;
        String ocrResult = null;
        PDDocument pdf = null;
        PDDocument pdDocument1 = null;
        try {
            pdf = PDDocument.load(pdfBytes);
            pdDocument1 = new PDDocument();
            pdDocument1.addPage(pdf.getPage(Integer.parseInt(pageNumber) - 1));
            PDFRenderer renderer = new PDFRenderer(pdDocument1);
            BufferedImage bufferedImage = renderer.renderImageWithDPI(0, 115);
            try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                ImageIO.write(bufferedImage, "png", baos);
                byte[] imageByteArray = baos.toByteArray();
                String encodedPageImage = Base64.getEncoder().encodeToString(imageByteArray);
                HttpHeaders headers = new HttpHeaders();
                headers.set(HttpHeaders.CONTENT_TYPE, "application/json");
                Map<String, String> payload = new HashMap<>();
                payload.put("image", encodedPageImage);
                HttpEntity<Map> request = new HttpEntity<>(payload, headers);
                logger.log("Before AWS ocr call with retry");
                //ResponseEntity<String> responseEntity = restTemplate.postForEntity("https://ocyscgwy71.execute-api.ap-south-1.amazonaws.com/default/paytm-uat-selection-elements", request, String.class);
                //ResponseEntity<String> responseEntity = restTemplate.postForEntity("https://n326gb30sj.execute-api.ap-south-1.amazonaws.com/Production/secmark-selection-elements-prod", request, String.class);
                ocrResult = new RetryHttp().ocrData("https://n326gb30sj.execute-api.ap-south-1.amazonaws.com/Production/secmark-selection-elements-prod",request);
                logger.log("after AWS ocr call "+ocrResult);
            }
        } catch (IOException e) {
        	logger.log("Found IOException for aws api");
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
