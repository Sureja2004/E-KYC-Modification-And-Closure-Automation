package com.secmark.scrapper.api.parser;

import java.util.Base64;
import java.util.Map;

import com.secmark.scrapper.api.service.OCRService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;


import com.secmark.scrapper.api.util.EngineTypeEnum;
import com.secmark.scrapper.api.vo.Field;
import com.secmark.scrapper.api.vo.FieldResult;
import com.secmark.scrapper.api.vo.PdfObjectForTees4J;
import com.secmark.scrapper.api.vo.Rule;


public class Tees4JParser {



    private OCRService ocrService=new OCRService();

    private String getText(byte[] pdfInput,Rule rule) {
        try {
//			final String uri = "http://139.59.40.180:8080/tesseract-api/api/v2/readpdf/"+rule.getPageNumber()+"/96";
//			RestTemplate restTemplate = new RestTemplate();
//			PdfObjectForTees4J objectForTees4J=new PdfObjectForTees4J();
//			objectForTees4J.setPdfContent(Base64.getEncoder().encodeToString(pdfInput));
//			String pageText=restTemplate.postForObject(uri, objectForTees4J, String.class);
//			System.out.println("***** "+pageText);
            String pageText = this.ocrService.readPDF(pdfInput, Integer.parseInt(rule.getPageNumber()), 96);
            return pageText;
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;

    }

    public synchronized FieldResult parse(Field field, Rule rule, byte[] pdfBytes,Map<String,String> PAGE_TEXT) {
        String text=null;
        String key=EngineTypeEnum.TEES4J.getEngine()+"_"+rule.getPageNumber();
        if(PAGE_TEXT.containsKey(key)) {
            text=PAGE_TEXT.get(key);
        }else {
            text= this.getText(pdfBytes,rule);
            PAGE_TEXT.put(key, text);
        }
        if(StringUtils.isBlank(text)) {
            return null;
        }
        return ParserLogic.parse(text, rule, field,true,pdfBytes);
    }
}
