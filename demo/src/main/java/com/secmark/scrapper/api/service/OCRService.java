package com.secmark.scrapper.api.service;



import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.stereotype.Service;

import com.secmark.scrapper.api.util.CommonUtils;

//import net.sourceforge.tess4j.Tesseract;
//import net.sourceforge.tess4j.TesseractException;


public class OCRService {

   // private Tesseract tesseract = getTesseract();
    /**
     * Reference : https://stackoverflow.com/questions/15033118/pdfbox-convert-pdf-to-image-byte
     * @param uploadFileBytes
     * @param dpi
     * @param pageno
     * @return
     * @throws IOException
     */
    public synchronized String readPDF(byte[] uploadFileBytes, Integer pageno, Integer dpi) throws IOException {
        String result = null;
        PDDocument pdf = PDDocument.load( uploadFileBytes );
        PDFRenderer renderer = new PDFRenderer(pdf);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(renderer.renderImageWithDPI(pageno-1, dpi), "png", out);

        byte[] imageByteArray = out.toByteArray();

        //File file = new File("/var/lib/tomcat8/temp/"+CommonUtils.generateRndmString()+".png");
        //File file = new File("/usr/local/tomcat/temp/"+CommonUtils.generateRndmString()+".png");
        File file = new File("/usr/share/tesseract-ocr/"+CommonUtils.generateRndmString()+".png");
        FileOutputStream fos = null;

        try {
            fos = new FileOutputStream(file);
            fos.write(imageByteArray);

           // result = tesseract.doOCR(file);
        } catch (FileNotFoundException e) {
            System.out.println("File not found" + e);
        } catch (IOException ioe) {
            System.out.println("Exception while writing file " + ioe);
            ioe.printStackTrace();
        }  finally {
            try {
                if (fos != null) {
                    fos.close();
                    file.delete();
                }
            } catch (IOException ioe) {
                System.out.println("Error while closing stream: " + ioe);
            }

        }
        return result;
    }


//    private static Tesseract getTesseract() {
//        Tesseract instance = new Tesseract();
//        //instance.setDatapath("C:\\Program Files\\Tesseract-OCR\\tessdata");
//        instance.setDatapath("/usr/share/tesseract-ocr/4.00/tessdata");
//        //instance.setDatapath("/usr/share/tessdata");
//        instance.setLanguage("eng");
//        //instance.setHocr(true);
//        return instance;
//    }

}
