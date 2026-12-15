package com.secmark.scrapper.api.parser;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.ParseContext;
//import org.apache.tika.parser.pdf.PDFParser;
//import org.apache.tika.parser.pdf.PDFParserConfig;
import org.apache.tika.sax.BodyContentHandler;
import org.springframework.stereotype.Service;

import com.secmark.scrapper.api.util.EngineTypeEnum;
import com.secmark.scrapper.api.vo.Field;
import com.secmark.scrapper.api.vo.FieldResult;
import com.secmark.scrapper.api.vo.Rule;


public class TikaParser {
    private String getText(byte[] pdfInput) {
        try {

            BodyContentHandler handler = new BodyContentHandler(-1);
            Metadata metadata = new Metadata();
            InputStream inputstream = new ByteArrayInputStream(pdfInput);
            ParseContext pcontext = new ParseContext();

            // parsing the document using PDF parser
//            PDFParser pdfparser = new PDFParser();
//            PDFParserConfig config = pdfparser.getPDFParserConfig();
//            config.setSortByPosition(true); // needed for text in correct order
//            pdfparser.setPDFParserConfig(config);
//            pdfparser.parse(inputstream, handler, metadata, pcontext);
            //return "handler.toString()";
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;

    }

    public FieldResult parse(Field field, Rule rule, byte[] pdfBytes,Map<String,String> PAGE_TEXT) {
        String text=null;
        String key=EngineTypeEnum.TIKA.getEngine()+"_"+rule.getPageNumber();
        if(PAGE_TEXT.containsKey(key)) {
            text=PAGE_TEXT.get(key);
        }else {
            text= this.getText(pdfBytes);
            PAGE_TEXT.put(key, text);
        }
        if(StringUtils.isBlank(text)) {
            return null;
        }
        return ParserLogic.parse(text, rule, field,true,pdfBytes);
    }
}

