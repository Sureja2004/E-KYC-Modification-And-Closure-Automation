package com.secmark.scrapper.api.parser;

import java.io.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.itextpdf.forms.PdfAcroForm;
import com.itextpdf.forms.fields.PdfFormField;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.PdfName;
import com.itextpdf.kernel.pdf.PdfResources;
import com.itextpdf.kernel.pdf.canvas.parser.PdfCanvasProcessor;
import com.itextpdf.kernel.pdf.canvas.parser.listener.LocationTextExtractionStrategy;
import com.itextpdf.kernel.pdf.canvas.parser.listener.RegexBasedLocationExtractionStrategy;
import com.itextpdf.signatures.PdfSignature;
import com.itextpdf.signatures.SignatureUtil;
import com.secmark.scrapper.api.util.IndianState;
import org.apache.commons.lang3.StringUtils;

import com.secmark.scrapper.api.vo.Field;
import com.secmark.scrapper.api.vo.FieldResult;
import com.secmark.scrapper.api.vo.Rule;

public class ParserLogic {

	private static String NUMERIC="NUMERIC";
	public static FieldResult parse(String text,Rule rule,Field field,boolean verifyText,byte[] pdfBytes) {


		if(verifyText && !isESignatureRule(rule) && !StringUtils.isBlank(rule.getVerifyText())) {
			if(text.indexOf(rule.getVerifyText())==-1){
				return null;
			}
		}

		Pattern p = null;
		if("textBelow".equals(rule.getType())) {
			try {
				return findLineBelow( text, rule, field);
			} catch (Exception e) {

			}

		}else if("textAbove".equals(rule.getType())) {
			try {
				return findLineAbove( text, rule, field);
			} catch (Exception e) {

			}

		}
        else if("eSign".equals(rule.getType())) {
            try {
                return findEsign(text, rule, field, pdfBytes);
            } catch (Exception e) {

            }
        }
        else if ("eSignStatus".equals(rule.getType())) {
            try {
                return findEsignStatus(text, rule, field, pdfBytes);
            } catch (Exception e) {
                return fill(field.getName(), "false", rule.getPageNumber(), rule.getLabel());
            }
        }
        else if ("eSignDate".equals(rule.getType())) {
            try {
                return findEsignDate(text, rule, field, pdfBytes);
            } catch (Exception e) {

            }
        }
        else if ("eSignDateTime".equals(rule.getType())) {
            try {
                return findEsignDateTime(text, rule, field, pdfBytes);
            } catch (Exception e) {

            }
        }
        else if("eSignMissingPageNos".equals(rule.getType())) {
            try {
                return findEsignMissingPageNos(text, rule, field, pdfBytes);
            } catch (Exception e) {

            }
        }
        else {
			if (rule.getExpression() != null) {
				p = Pattern.compile(rule.getExpression(), Pattern.DOTALL);
			} else {
				String expression = rule.getTextOne() + "(.*?)" + rule.getTextTwo();
				p = Pattern.compile(expression, Pattern.DOTALL);
			}
			Matcher m = p.matcher(text);
			while (m.find()) {
				String value = m.group(1);
				if(rule.getRemoveChars()!=null) {
					value=value.replaceAll(rule.getRemoveChars(), "");
				}

				
				if(NUMERIC.equals(rule.getRemoveChars())) {
					value=value.replaceAll("[^\\d.]", "");
				}

				if(rule.getFindCharacter()!=null) {
					if(value.indexOf(rule.getFindCharacter())!=-1) {
						value=rule.getActualValue();
					}else {
						value="";
					}
				}

				if (field.getFieldType().equals("TEXT")) {
					if(Boolean.TRUE.toString().equals(rule.getIgnoreIfBlank())) {
						return null;
					}else {
						if(!StringUtils.isBlank(rule.getMatches())) {
							String regex = rule.getMatches();
							// Compile the ReGex
							p = Pattern.compile(regex);

							// Pattern class contains matcher() method
							// to find matching between given
							// PAN Card number using regular expression.
							m = p.matcher(value);

							boolean matches=m.matches();

							if(matches) {

								return fill(field.getName(), value, rule.getPageNumber(),rule.getLabel());
							}else{
								return  fill(field.getName(), null, rule.getPageNumber(),rule.getLabel());
							}
						}
						if(field.getName().equals("country")) {
							String[] lines = value.split("\n");
							String lastWord = "";
							if(lines.length > 0){
								String thirdLine = lines[2].trim();
								String[] words = thirdLine.split("\\s+");
								if (words.length > 0) {
									lastWord = words[words.length - 1];
								}
							}
							return  fill(field.getName(), lastWord.trim(), rule.getPageNumber(),rule.getLabel());
						}
						return  fill(field.getName(), value.trim(), rule.getPageNumber(),rule.getLabel());
					}


				} else if (field.getFieldType().equals("RADIO")) {

					//split by space. the option itself may contain space
					String[] radioValues =null;
					if(!StringUtils.isBlank(rule.getSplitValuesBy())) {
						radioValues = value.trim().split(rule.getSplitValuesBy());
					}else {
						radioValues = value.trim().split("\\s+");
					}
					//where special characters can appear when split by space
					String[] possibleSplitCharPositions=field.getSplitCharPositions().split(",");
					String[] valueOptions=field.getValueOptions().split(",");//possible values for radio
					int specialCharPosition=0;
					//for all string text split by space check if we get special character which denotes that this radio is checked
					for (String radioValue : radioValues) {
						if(StringUtils.isBlank(radioValue)) {
							continue;//dont consider blank
						}
						//possible special character may be multiple (depends upon ocr)
						String[] splitChars=field.getSplitCharacter().split(",");
						for(String splitChar:splitChars) {
							if(radioValue.indexOf(splitChar)!=-1) { //found special char?
								int i=0;
								boolean valueFound=false;
								for(String possibleSplitCharPosition:possibleSplitCharPositions) {
									//at what position you found special char? get the possible option from array based on that
									if(specialCharPosition==Integer.parseInt(possibleSplitCharPosition)) {
										valueFound=true;
										return fill(field.getName(), valueOptions[i], rule.getPageNumber(),rule.getLabel());
									}
									i++;
								}
								if(!valueFound && !StringUtils.isBlank(rule.getSanitize())) {
									String[] sanitizeArray=rule.getSanitize().split(" ");
									radioValue=radioValue.replaceAll("[^\\w\\s*]+", "");
									for(String santizeArr:sanitizeArray) {
										radioValue=radioValue.replaceAll(santizeArr, "");
									}
									return fill(field.getName(), radioValue, rule.getPageNumber(),rule.getLabel());
								}
							}
						}
						specialCharPosition++;
					}
				}else if (field.getFieldType().equals("CHECKBOX")) {
					//split by space. the option itself may contain space
					String[] radioValues = value.trim().split(" ");
					//where special characters can appear when split by space
					String[] possibleSplitCharPositions=field.getSplitCharPositions().split(",");
					String[] valueOptions=field.getValueOptions().split(",");//possible values for radio
					int specialCharPosition=0;
					//for all string text split by space check if we get special character which denotes that this radio is checked
					for (String radioValue : radioValues) {
						//possible special character may be multiple (depends upon ocr)
						String[] splitChars=field.getSplitCharacter().split(",");
						for(String splitChar:splitChars) {
							if(radioValue.indexOf(splitChar)!=-1) { //found special char?
								int i=0;
								for(String possibleSplitCharPosition:possibleSplitCharPositions) {
									//at what position you found special char? get the possible option from array based on that
									if(specialCharPosition==Integer.parseInt(possibleSplitCharPosition)) {
										//	System.out.println(field.getName() + "   " + valueOptions[i]);
										return fill(field.getName(), valueOptions[i], rule.getPageNumber(),rule.getLabel());
									}
									i++;
								}
							}
						}
						specialCharPosition++;
					}
				}
			}
		}
		if(Boolean.TRUE.toString().equals(rule.getIgnoreIfBlank())) {
			return null;
		}else {
			return fill(field.getName(), null, rule.getPageNumber(),rule.getLabel());
		}

	}

	private static boolean isESignatureRule(Rule rule) {
		return "eSign".equals(rule.getType()) || "eSignDate".equals(rule.getType())
				|| "eSignDateTime".equals(rule.getType());
	}

    private static FieldResult findEsign(String text, Rule rule, Field field, byte[] pdfBytes) throws IOException {
        if (rule.isMatchSignaturePurpose() && !containsPurpose(text, rule)) {
            return fill(field.getName(), null, rule.getPageNumber(), rule.getLabel());
        }
        try (PdfDocument pdfDoc = new PdfDocument(new PdfReader(new ByteArrayInputStream(pdfBytes)))) {
            SignatureUtil signUtil = new SignatureUtil(pdfDoc);
            String signatureFieldName = getSignatureFieldNameForPage(pdfDoc, signUtil, rule);
            if (signatureFieldName == null) {
                return fill(field.getName(), null, rule.getPageNumber(), rule.getLabel());
            }

            PdfSignature signature = signUtil.getSignature(signatureFieldName);
            String signerName = signature == null ? null : signature.getName();
            if (StringUtils.isBlank(signerName)) {
                signerName = signerNameFromFieldName(signatureFieldName);
            }
            if (StringUtils.isBlank(signerName) && rule.isSignatureAppearanceName()) {
                signerName = signerNameFromAppearance(pdfDoc, signatureFieldName);
            }
            return fill(field.getName(), signerName, rule.getPageNumber(), rule.getLabel());
        }
    }

    private static String signerNameFromAppearance(PdfDocument pdfDoc, String signatureFieldName) {
        PdfAcroForm form = PdfAcroForm.getAcroForm(pdfDoc, false);
        if (form == null || form.getField(signatureFieldName) == null) return null;
        var widgets = form.getField(signatureFieldName).getWidgets();
        if (widgets == null) return null;
        for (var widget : widgets) {
            try {
                var appearance = widget.getPdfObject().getAsDictionary(PdfName.AP);
                var normal = appearance == null ? null : appearance.getAsStream(PdfName.N);
                if (normal == null) continue;
                var resources = normal.getAsDictionary(PdfName.Resources);
                var strategy = new LocationTextExtractionStrategy();
                new PdfCanvasProcessor(strategy).processContent(normal.getBytes(),
                        resources == null ? new PdfResources() : new PdfResources(resources));
                Matcher name = Pattern.compile("(?is)Digitally\\s+Signed\\s+by\\s*:?\\s*Name\\s*:\\s*(.+?)\\s+Date\\s*:")
                        .matcher(strategy.getResultantText());
                if (name.find()) return name.group(1).replaceAll("\\s+", " ").trim();
            } catch (RuntimeException ignored) {
                // Some signature appearances contain only graphics.
            }
        }
        return null;
    }

    private static FieldResult findEsignStatus(String text, Rule rule, Field field, byte[] pdfBytes) throws IOException {
        try (com.itextpdf.kernel.pdf.PdfDocument pdfDoc = new com.itextpdf.kernel.pdf.PdfDocument(
                new com.itextpdf.kernel.pdf.PdfReader(new ByteArrayInputStream(pdfBytes)))) {
            SignatureUtil signUtil = new SignatureUtil(pdfDoc);
            boolean signed = signUtil.getSignatureNames().stream().anyMatch(signUtil::signatureCoversWholeDocument);
            return fill(field.getName(), Boolean.toString(signed), rule.getPageNumber(), rule.getLabel());
        }
    }

    private static FieldResult findEsignDate(String text, Rule rule, Field field, byte[] pdfBytes) throws IOException {
        if (rule.isMatchSignaturePurpose() && !containsPurpose(text, rule)) {
            return fill(field.getName(), null, rule.getPageNumber(), rule.getLabel());
        }
        try (com.itextpdf.kernel.pdf.PdfDocument pdfDoc = new com.itextpdf.kernel.pdf.PdfDocument(
                new com.itextpdf.kernel.pdf.PdfReader(new ByteArrayInputStream(pdfBytes)))) {
            SignatureUtil signUtil = new SignatureUtil(pdfDoc);
            String date = null;
            String signatureFieldName = getSignatureFieldNameForPage(pdfDoc, signUtil, rule);
            if (signatureFieldName != null) {
                PdfSignature signature = signUtil.getSignature(signatureFieldName);
                if (signature != null && signature.getDate() != null) {
                    Matcher matcher = Pattern.compile("D:(\\d{4})(\\d{2})(\\d{2})")
                            .matcher(signature.getDate().toUnicodeString());
                    if (matcher.find()) date = matcher.group(1) + "-" + matcher.group(2) + "-" + matcher.group(3);
                }
            }
            return fill(field.getName(), date, rule.getPageNumber(), rule.getLabel());
        }
    }

    private static FieldResult findEsignDateTime(String text, Rule rule, Field field, byte[] pdfBytes) throws IOException {
        try (PdfDocument pdfDoc = new PdfDocument(new PdfReader(new ByteArrayInputStream(pdfBytes)))) {
            SignatureUtil signUtil = new SignatureUtil(pdfDoc);
            String dateTime = null;
            String signatureFieldName = getSignatureFieldName(signUtil.getSignatureNames(), rule);
            if (signatureFieldName != null) {
                PdfSignature signature = signUtil.getSignature(signatureFieldName);
                if (signature != null && signature.getDate() != null) {
                    Matcher matcher = Pattern.compile(
                            "D:(\\d{4})(\\d{2})(\\d{2})(\\d{2})?(\\d{2})?(\\d{2})?(Z|[+-]\\d{2}'?\\d{2}'?)?")
                            .matcher(signature.getDate().toUnicodeString());
                    if (matcher.find()) {
                        String date = matcher.group(1) + "-" + matcher.group(2) + "-" + matcher.group(3);
                        String hour = matcher.group(4) == null ? null : matcher.group(4);
                        String minute = matcher.group(5) == null ? null : matcher.group(5);
                        String second = matcher.group(6) == null ? null : matcher.group(6);
                        if (hour != null && minute != null && second != null) {
                            String zone = matcher.group(7);
                            if (zone != null && !"Z".equals(zone)) {
                                zone = zone.replace("'", "");
                                zone = zone.substring(0, 3) + ":" + zone.substring(3);
                            }
                            dateTime = date + "T" + hour + ":" + minute + ":" + second
                                    + (zone == null ? "" : zone);
                        } else {
                            dateTime = date;
                        }
                    }
                }
            }
            return fill(field.getName(), dateTime, rule.getPageNumber(), rule.getLabel());
        }
    }

    private static String getSignatureFieldName(List<String> signatureNames, Rule rule) {
        int signatureIndex = 0;
        if (!StringUtils.isBlank(rule.getSignatureIndex())) {
            try {
                signatureIndex = Integer.parseInt(rule.getSignatureIndex());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return signatureIndex >= 0 && signatureIndex < signatureNames.size()
                ? signatureNames.get(signatureIndex) : null;
    }

    private static String getSignatureFieldNameForPage(PdfDocument pdfDoc, SignatureUtil signUtil, Rule rule) {
        final int requestedPage;
        try {
            requestedPage = Integer.parseInt(rule.getPageNumber());
        } catch (NumberFormatException ignored) {
            return null;
        }

        List<String> signatureNames = signUtil.getSignatureNames();
        PdfAcroForm acroForm = PdfAcroForm.getAcroForm(pdfDoc, false);
        if (acroForm == null) return null;

        if (rule.isBottomSignature()) {
            if (requestedPage < 1 || requestedPage > pdfDoc.getNumberOfPages()) return null;
            String selected = null;
            float lowest = Float.MAX_VALUE;
            for (String name : signatureNames) {
                PdfFormField signatureField = acroForm.getField(name);
                if (signatureField == null || signatureField.getWidgets() == null) continue;
                for (var widget : signatureField.getWidgets()) {
                    if (widget.getPageObject() == null || widget.getRectangle() == null
                            || pdfDoc.getPageNumber(widget.getPageObject()) != requestedPage) continue;
                    var rect = widget.getRectangle().toRectangle();
                    if (rect.getWidth() > 0 && rect.getHeight() > 0 && rect.getBottom() < lowest) {
                        lowest = rect.getBottom();
                        selected = name;
                    }
                }
            }
            return selected;
        }

        if (rule.isMatchSignaturePurpose()) {
            if (StringUtils.isBlank(rule.getVerifyText()) || requestedPage < 1
                    || requestedPage > pdfDoc.getNumberOfPages()) return null;
            String expression = Arrays.stream(rule.getVerifyText().trim().split("\\s+"))
                    .map(Pattern::quote).collect(java.util.stream.Collectors.joining("\\s+"));
            var locations = new RegexBasedLocationExtractionStrategy(
                    Pattern.compile(expression, Pattern.CASE_INSENSITIVE));
            new PdfCanvasProcessor(locations).processPageContent(pdfDoc.getPage(requestedPage));
            for (var location : locations.getResultantLocations()) {
                float y = location.getRectangle().getY() + location.getRectangle().getHeight() / 2;
                String selected = null;
                float distance = Float.MAX_VALUE;
                for (String name : signatureNames) {
                    PdfFormField signatureField = acroForm.getField(name);
                    if (signatureField == null || signatureField.getWidgets() == null) continue;
                    for (var widget : signatureField.getWidgets()) {
                        if (widget.getPageObject() == null
                                || pdfDoc.getPageNumber(widget.getPageObject()) != requestedPage
                                || widget.getRectangle() == null) continue;
                        var rect = widget.getRectangle().toRectangle();
                        if (y < rect.getBottom() || y > rect.getTop()) continue;
                        float horizontalDistance = Math.abs(rect.getLeft() - location.getRectangle().getRight());
                        if (horizontalDistance < distance) {
                            selected = name;
                            distance = horizontalDistance;
                        }
                    }
                }
                if (selected != null) return selected;
            }
            return null;
        }

        if (!StringUtils.isBlank(rule.getSignatureIndex())) {
            String selected = getSignatureFieldName(signatureNames, rule);
            return selected != null && signaturePageNumber(pdfDoc, acroForm, selected) == requestedPage
                    ? selected : null;
        }

        for (String signatureName : signatureNames) {
            if (signaturePageNumber(pdfDoc, acroForm, signatureName) == requestedPage) return signatureName;
        }
        return null;
    }

    private static boolean containsPurpose(String text, Rule rule) {
        if (text == null || StringUtils.isBlank(rule.getVerifyText())) return false;
        return text.replaceAll("\\s+", " ").toLowerCase(Locale.ROOT)
                .contains(rule.getVerifyText().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT));
    }

    private static int signaturePageNumber(PdfDocument pdfDoc, PdfAcroForm acroForm, String signatureName) {
        PdfFormField signatureField = acroForm.getField(signatureName);
        if (signatureField == null || signatureField.getWidgets() == null) return -1;
        for (var widget : signatureField.getWidgets()) {
            if (widget.getPageObject() != null) {
                int pageNumber = pdfDoc.getPageNumber(widget.getPageObject());
                if (pageNumber > 0) return pageNumber;
            }
        }
        return -1;
    }

    private static String signerNameFromFieldName(String signatureFieldName) {
        Matcher matcher = Pattern.compile("^\\d+(.+?)\\d+Sign(?:ed)?", Pattern.CASE_INSENSITIVE)
                .matcher(signatureFieldName);
        if (!matcher.find()) return null;
        return matcher.group(1).replaceAll("\\s+", " ").trim();
    }

    private static FieldResult findEsignMissingPageNos(String text, Rule rule, Field field, byte[] pdfBytes) throws IOException{

        PdfDocument pdfDoc = new PdfDocument(new PdfReader(new ByteArrayInputStream(pdfBytes)));
        SignatureUtil signUtil = new SignatureUtil(pdfDoc);
        PdfAcroForm acroForm = PdfAcroForm.getAcroForm(pdfDoc, false);
        List<Integer> unsignedPages = new ArrayList<>();

        List<String> sigNames = signUtil.getSignatureNames();
        Set<Integer> signedPages = new HashSet<>();

        for (String sigName : sigNames) {
            PdfFormField field1 = acroForm.getField(sigName);
            if (field != null && field1.getWidgets() != null && !field1.getWidgets().isEmpty()) {
                // take the first widget and find its page
                int pageNum = pdfDoc.getPageNumber(field1.getWidgets().get(0).getPageObject());
                signedPages.add(pageNum);
            }
        }

        // Collect unsigned pages
        for (int i = 1; i <= pdfDoc.getNumberOfPages(); i++) {
            if (!signedPages.contains(i)) {
                unsignedPages.add(i);
            }
        }

        pdfDoc.close();

        return fill(field.getName(), unsignedPages.toString(), rule.getPageNumber(),rule.getLabel());
    }

	private static FieldResult findLineAbove(String text, Rule rule, Field field) throws IOException{
		Reader inputString = new StringReader(text);
		BufferedReader br=new BufferedReader(inputString);
		String line;
		boolean lineFound=false;
		Map<Integer, String> LINE_INFO=new HashMap<>();
		int lineCount=0;
		while((line=br.readLine())!=null)
		{
			LINE_INFO.put(lineCount, line);
			lineCount++;

			if(line.contains(rule.getTextOne())){
				lineFound=true;
				line=LINE_INFO.get(lineCount-(Integer.parseInt(rule.getLine())+1));
				if(rule.getRemoveChars()!=null) {
					line=line.replaceAll(rule.getRemoveChars(), "");
				}
				if(!StringUtils.isBlank(line)) {
					if(rule.getExtractRegexText() != null) {
						line = extractTextByRegex(rule.getExtractRegexText(), line);
					}
					if(!StringUtils.isBlank(rule.getMatches())) {
						String regex = rule.getMatches();
						// Compile the ReGex
						Pattern p = Pattern.compile(regex);

						// Pattern class contains matcher() method
						// to find matching between given
						// PAN Card number using regular expression.
						Matcher m = p.matcher(line);

						boolean matches=m.matches();

						if(matches) {

							return fill(field.getName(), line, rule.getPageNumber(),rule.getLabel());
						}
					}else {
						if("dateOfBirth".equals(field.getName()) && line.contains("SINGLE")){
							continue;
						}
                        // if("bankAccountNumber".equals(field.getName())){
                            // Matcher m = Pattern.compile("\\d+").matcher(line);
                            // line =  m.find() ? m.group() : null;
                        // }
						return fill(field.getName(), line, rule.getPageNumber(),rule.getLabel());
					}

				}else {
					return null;
				}

			}
		}
		return null;
	}

	private static String extractTextByRegex(String extractRegexText, String line) {
		Pattern pattern = Pattern.compile(extractRegexText);
		Matcher matcher = pattern.matcher(line);
		return  matcher.find() ? matcher.group(0) : line;
	}

	private static FieldResult findLineBelow(String text, Rule rule, Field field) throws IOException {

		Reader inputString = new StringReader(text);
		BufferedReader br=new BufferedReader(inputString);
		StringBuffer sb=new StringBuffer();
		String line;
		boolean lineFound=false;
		int lineNumber=0;
		int totalLinesToRead=0;
		int linesRead=0;
		if(!StringUtils.isBlank(rule.getTotalLinesToRead())) {
			totalLinesToRead=Integer.parseInt(rule.getTotalLinesToRead());
		}
			while((line=br.readLine())!=null)
			{
				if (lineFound) {
					lineNumber++;
				}
	
				if(lineFound && (lineNumber==Integer.parseInt(rule.getLine())) || linesRead>0) {

					if(rule.getRemoveChars()!=null) {
						line=line.replaceAll(rule.getRemoveChars(), "");
						line=line.replace(rule.getRemoveChars(), "");
						if(rule.getRemovePreceedingChars() != null){
							line=line.replaceAll(rule.getRemovePreceedingChars(), "");
							line=line.replace(rule.getRemovePreceedingChars(), "");
						}
						if(line.length()==0 && linesRead==totalLinesToRead){
							return fill(field.getName(), sb.toString(), rule.getPageNumber(),rule.getLabel());
						}
					}
	
					if(rule.getExtractRegexText() !=null) {
						line = extractTextByRegex(rule.getExtractRegexText(), line);
						for (char ch : line.toCharArray()) {
							System.out.println((int) ch + " : " + ch);
						}
						return fill(field.getName(), line, rule.getPageNumber(),rule.getLabel());
					}
	
					if(!StringUtils.isBlank(line)) {
	
						if(totalLinesToRead==0) {
	
							if(!StringUtils.isBlank(rule.getMatches())) {
								String regex = rule.getMatches();
								Pattern p = Pattern.compile(regex);
								Matcher m = p.matcher(line);
								boolean matches=m.matches();
								if(matches) {
									return fill(field.getName(), line, rule.getPageNumber(),rule.getLabel());
								}
							}
							else {
								if(field.getName().contains("Birth") && !line.isEmpty() ){
									String inputDate = line.trim(); // "10/08/2006"
									DateTimeFormatter inputFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd");
									LocalDate date = LocalDate.parse(inputDate, inputFormatter);
									DateTimeFormatter outputFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd");
									line = date.format(outputFormatter);
								}
                                if(field.getName().equals("state")){
                                    line = extractState(line);
                                }
                                if(field.getName().equals("city")){
                                    line = extractCity(line);
                                }
								return fill(field.getName(), line, rule.getPageNumber(),rule.getLabel());
							}
	
						}
						else if(linesRead!=totalLinesToRead){
							if(!line.toLowerCase().contains("signat")) { //workaround for finding address
								sb.append(line);
								linesRead++;
							}
						}
						//all lines have been read?
						if((totalLinesToRead!=0) && linesRead==totalLinesToRead) {

							return fill(field.getName(), sb.toString(), rule.getPageNumber(),rule.getLabel());
						}
					}
					else {
						sb.append(line);
						linesRead++;
						continue;
					}
				}
				if(line.indexOf(rule.getTextOne())!=-1){
					lineFound=true;
				}
		}
		
		return null;
	}

	private static FieldResult fill(String fieldName,String value,String pageNumber,String label) {
		FieldResult fieldResult=new FieldResult();
		if(fieldName.equals("dateOfBirth") && !StringUtils.isBlank(value)) {
			value=value.replace("●", ""); //workaround because of only one occurance of such incidence
		}
		if("proofPanFullName".equals(fieldName)){
			value = value!=null && value.length()>10 ? /* value.substring(10, value.length()) */value.replaceAll("Name:","").replaceAll("\\n", " ").replaceAll("\\t", " ").trim() : value;
		}
		fieldResult.setValue(value);;
		fieldResult.setPageNumber(pageNumber);
		if(!StringUtils.isBlank(label)) {
			fieldResult.setLabel(label);
		}
		fieldResult.setFieldName(fieldName);
		return fieldResult;
	}

	private static String extractAddressSection(String text) {
        // Identify the start and end markers for the address section
        String startMarker = "ADDRESS FOR RESIDENCE/CORRESPONDENCE:";
        String endMarker = "PERMANENT ADDRESS OF RESIDENT APPLICANT";

        // Extract the section containing the address
        int startIndex = text.indexOf(startMarker);
        int endIndex = text.indexOf(endMarker);
		if(startIndex==-1 || endIndex==-1){
			return "";
		}
        return text.substring(startIndex, endIndex).trim();
    }

    private static String rearrangeAddress(String addressSection) {
		// Split the address section into lines
		String[] lines = addressSection.split("\n");
	
		// Initialize variables to store different components of the address
		String mainAddress = "";
		String city = "";
		String state = "";
		String pinCode = "";
		String country = "";
		String district = "";
	
		// Process each line to extract the components
		for (String line : lines) {
			line = line.trim();
			if(line.startsWith("ADDRESS FOR RESIDENCE/CORRESPONDENCE:")){
				mainAddress += line;
			} else if (line.startsWith("CITY/TOWN/VILLAGE:")) {
				state = line.replace("CITY/TOWN/VILLAGE:", "").replace("PIN CODE","").trim();
			} else if (line.startsWith("STATE:") || line.contains("STATE:")) {
				city = line.replace("STATE:", "").trim();
			} else if (line.startsWith("PIN CODE") || line.contains("PIN CODE")) {
				pinCode = lines[lines.length - 1].trim(); // PIN Code is usually the last line
			} else if (line.startsWith("COUNTRY:") || line.contains("COUNTRY:")) {
				district = line.replace("COUNTRY:", "").replace("DISTRICT:", "").trim();
			} else if(line.contains("India")) {
				country = line;
			} else {
				// Assume that the remaining lines are part of the main address
				mainAddress += line + ", ";
			}
		}
	
		// Remove the last comma and space from the main address
		if (mainAddress.endsWith(", ")) {
			mainAddress = mainAddress.substring(0, mainAddress.length() - 2);
		}
		if (mainAddress.length() >= 6) {
			String potentialPinCode = mainAddress.substring(mainAddress.length() - 6);
			if (potentialPinCode.matches("\\d{6}")) { // Checks if the last 6 chars are digits
				pinCode = potentialPinCode;
				mainAddress = mainAddress.substring(0, mainAddress.length() - 8).trim(); // Remove pinCode and trailing comma
			}
		}
	
		// Combine the components into a full, rearranged address
		return String.format("%s, %s, %s, %s, %s, %s",
				mainAddress, city, district, state, country, pinCode).trim();
	}

    public static String extractState(String input) {
        if (input == null || input.isEmpty()) {
            return null;
        }

        for (IndianState state : IndianState.values()) {
            String stateName = state.getStateName();
            if (input.toLowerCase().contains(stateName.toLowerCase())) {
                return stateName; // return nicely formatted state name
            }
        }
        return null; // no state found
    }

    public static String extractCity(String input) {
        String state = extractState(input);
        if (state == null) {
            return null; // no state, can't decide city
        }

        // Split before the state
        int stateIndex = input.toLowerCase().indexOf(state.toLowerCase());
        if (stateIndex > 0) {
            String cityPart = input.substring(0, stateIndex).trim();
            // City might have multiple words (e.g. "New Delhi")
            return cityPart;
        }

        return null;
    }

}
