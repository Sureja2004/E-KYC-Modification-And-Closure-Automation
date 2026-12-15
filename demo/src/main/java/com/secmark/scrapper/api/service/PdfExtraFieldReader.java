package com.secmark.scrapper.api.service;


import java.security.Security;
import java.util.Base64;
import java.util.HashSet;
import java.util.Map;

import com.secmark.scrapper.api.parser.ITextParser;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.itextpdf.text.pdf.PdfReader;
import com.itextpdf.text.pdf.parser.PdfTextExtractor;
import com.secmark.scrapper.api.vo.PdfObjectForTees4J;
import com.secmark.scrapper.api.vo.PdfScrapperResult;


public class PdfExtraFieldReader {
	private final Logger logger = LoggerFactory.getLogger(this.getClass());


	private PdfSignatureInfo pdfSignatureInfo=new PdfSignatureInfo();
	private  ITextParser iTextParser=new ITextParser();

	public void getEzxtraFields(byte[] pdfBytes, PdfScrapperResult pdfScrapperResult, Map<String, String> page_text ) {

		PdfReader reader;
		final String MISMATCH = "ACKNOWLEDGEMENT LETTER";
		final String KRA_MATCH = "VERIFIED";
		final int KRA_VERIFIED_PAGE_NUMBER = 38;
		int mismatchPageNumber = 0;
		boolean isKraVerified = Boolean.FALSE;
		boolean corrAddressSameAsPermanent = Boolean.FALSE;
		final int correspondanceAddressPageNumber = 15;
		final String SIGNATURE_PAGE_MATCH = "Signature as per our records";
		final String  PAN_MATCH = "Permanent Account Number";
		final String  ADHAR_MATCH = "DigiLocker Verified e-Aadhaar";
		final String  PHOTO_PAGE_START = "Signed by:";
		final String  PHOTO_PAGE_START2 = "eSigned document:";
		int signturePageNumber = 0;
		HashSet<Integer> noSignaturePageNumbers = new HashSet<Integer>();


		try {
			String textFromPage = null;
			reader = new PdfReader(pdfBytes);

			int noOfPages = reader.getNumberOfPages();

			pdfScrapperResult.setTotalPages(noOfPages);

			for (int index = 1; index<=noOfPages; index++) {


				noSignaturePageNumbers.add(index);
				textFromPage=page_text.get(Integer.toString(index));

				if (textFromPage.contains(MISMATCH)) {
					mismatchPageNumber = index;
					logger.debug("MisMatch String Page Number : " + mismatchPageNumber);
				}

				if (textFromPage.contains(SIGNATURE_PAGE_MATCH)) {
					signturePageNumber = index;
					logger.debug("Signature Page Number : " + signturePageNumber);
					pdfScrapperResult.setPhysicalSignaturePage(signturePageNumber);
				}
				
				if((index==KRA_VERIFIED_PAGE_NUMBER || index==38) && textFromPage.contains(KRA_MATCH) ) {
					pdfScrapperResult.addKraVerifiedPageNumber(index);
					isKraVerified = Boolean.TRUE;
					pdfScrapperResult.setKraVerified(isKraVerified);
				}

				if((index==correspondanceAddressPageNumber || index ==15) && (textFromPage.contains("\u2714 Same as Current") || textFromPage.contains("\u2714Same as Current") || textFromPage.contains("details\n\u2714") )){
					corrAddressSameAsPermanent = Boolean.TRUE;
					pdfScrapperResult.setCorrespondanceAddressSameAsPermanent(corrAddressSameAsPermanent);
				}
			}

			for (int index = 1; index<=noOfPages; index++) {


				noSignaturePageNumbers.add(index);
				textFromPage=page_text.get("OCRAPI"+Integer.toString(index));
				if(textFromPage !=null) {

					if(textFromPage.contains(PAN_MATCH)) {
						logger.debug("PanCard Page Number : " + index);
						pdfScrapperResult.setPanCardPageNumber(index);
					}

					if(textFromPage.contains(ADHAR_MATCH)) {
						pdfScrapperResult.setAdharCardPageNumber(index);
						logger.debug("Adhar Page Number : " + index);
					}
					if(textFromPage.startsWith(PHOTO_PAGE_START) || textFromPage.startsWith(PHOTO_PAGE_START2)) {
						pdfScrapperResult.setPhotoPageNumber(index);
						logger.debug("Photo Page Number : " + index);
					}
				}

				logger.debug("MisMatch String Page Number set to Max Page No due to multiple occurence : " + mismatchPageNumber);
				logger.debug("Is KRA Verified : " + isKraVerified);

				BouncyCastleProvider provider = new BouncyCastleProvider();
				Security.addProvider(provider);


				reader.close();
			}
		} catch (Exception e) {
			e.printStackTrace();
		}

	}

	private static String getText(byte[] pdfInput,int pageNumber) {
		try {
			final String uri = "http://139.59.40.180:8080/tesseract-api/"+"api/v2/readpdf/"+pageNumber+"/96";
			RestTemplate restTemplate = new RestTemplate();
			PdfObjectForTees4J objectForTees4J=new PdfObjectForTees4J();
			objectForTees4J.setPdfContent(Base64.getEncoder().encodeToString(pdfInput));
			String pageText=restTemplate.postForObject(uri, objectForTees4J, String.class);
			//	logger.debug("***** "+pageText);
			return pageText;
		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;

	}

}
