package com.secmark.scrapper.api.service;

import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import com.secmark.scrapper.api.vo.FieldResult;
import com.secmark.scrapper.api.vo.ProofInformationVO;


public class ProofService {

	public void matchProofs(List<FieldResult> results, Map<String, String> PAGE_TEXT,final ProofInformationVO proofInformation) {
		String fullName=null;
		String aadharNumber=null;
		String bankAccountNumber=null;

		this.matchFullName(results, fullName, proofInformation, PAGE_TEXT);
		this.matchFatherHusbandName(results, fullName, proofInformation, PAGE_TEXT);
		this.matchAccountNumber(results, bankAccountNumber, proofInformation, PAGE_TEXT);
		this.sanitizeProofAadharFatherHusbandName(results,PAGE_TEXT);
	}




	    //Clear values for fatherHusbandName because it may contain unwanted characters
		private void sanitizeProofAadharFatherHusbandName(List<FieldResult> results, Map<String, String> pAGE_TEXT) {
			String fatherHusbandName=null;
			for(FieldResult fr:results) {
				if("fatherHusbandName".equals(fr.getFieldRole()) && !StringUtils.isBlank(fr.getValue())) {
					fatherHusbandName=fr.getValue();
					break;
				}
			}

			boolean found=false;
			for(FieldResult fr:results) {
				if("proofAadharFatherHusbandName".equals(fr.getFieldRole()) && !StringUtils.isBlank(fr.getValue())) {
					if(found) {
						fr.setValue("");
					}
					String foundName=fr.getValue();
					foundName=foundName.replace("W/O,", "");
					fr.setValue(foundName);
					if(fr.getValue().contains(fatherHusbandName)) {
						fr.setValue(fatherHusbandName);
						found=true;
					}
				}
			}

	}




		//Match full name
		private void matchAccountNumber(List<FieldResult> results,String accountNumber,ProofInformationVO proofInformation,Map<String, String> PAGE_TEXT) {
			for(FieldResult fr:results) {
				if("bankAccountNumber".equals(fr.getFieldRole()) && !StringUtils.isBlank(fr.getValue())) {
					accountNumber=fr.getValue();
					break;
				}
			}
			boolean found=false;
			int relevantPageNumber=0;
			boolean isBankStatementPresent=false;
			for(int i=(proofInformation.getStartPage()+1);i<=proofInformation.getEndPage();i++) {
				String text=PAGE_TEXT.get("OCRAPI"+i);
				if(text!=null) {
					String[] lines = text.split(System.getProperty("line.separator"));
					String findText="account";

					for(String line:lines) {
						if(line.indexOf(findText)!=-1) {
							isBankStatementPresent=true;
							relevantPageNumber=i;
						}
					}
					if(isBankStatementPresent) {
						for(String line:lines) {
							String newLine=line.replaceAll("\\s", "");
							String newFullName=accountNumber.replaceAll("\\s", "");
							if(newLine.indexOf(newFullName)!=-1) {
								this.addField(i,"bankAccountNumber",accountNumber,results);
								found=true;
							}
						}
					}
				}

			}
			if(isBankStatementPresent && !found) {
				this.addField(relevantPageNumber,"bankAccountNumber","Not found",results);
			}
		}

	//Match full name
	private void matchFullName(List<FieldResult> results,String fullName,ProofInformationVO proofInformation,Map<String, String> PAGE_TEXT) {
		for(FieldResult fr:results) {
			if("fullName".equals(fr.getFieldRole()) && !StringUtils.isBlank(fr.getValue())) {
				fullName=fr.getValue();
				break;
			}
		}
		boolean found=false;
		for(int i=(proofInformation.getStartPage()+1);i<=proofInformation.getEndPage();i++) {
			String text=PAGE_TEXT.get("OCRAPI"+i);
			if(text!=null) {
				String[] lines = text.split(System.getProperty("line.separator"));
				for(String line:lines) {
					String newLine=line.replaceAll("\\s", "");
					if(fullName!=null){
						String newFullName=fullName.replaceAll("\\s", "");
						if(newLine!=null && newLine.indexOf(newFullName)!=-1) {
							this.addField(i,"fullName",fullName,results);
							found=true;
						}
					}

				}
			}
		}
		if(!found) {
			this.addField(proofInformation.getStartPage(),"fullName","Not found",results);
		}
	}

	  //Match fatherHusband name
		private void matchFatherHusbandName(List<FieldResult> results,String fullName,ProofInformationVO proofInformation,Map<String, String> PAGE_TEXT) {
			for(FieldResult fr:results) {
				if("fatherHusbandName".equals(fr.getFieldRole()) && !StringUtils.isBlank(fr.getValue())) {
					fullName=fr.getValue();
					break;
				}
			}
			boolean found=false;
			for(int i=(proofInformation.getStartPage()+1);i<=proofInformation.getEndPage();i++) {
				String text=PAGE_TEXT.get("OCRAPI"+i);
				if(text!=null) {
					String[] lines = text.split(System.getProperty("line.separator"));
					for(String line:lines) {
						String newLine=line.replaceAll("\\s", "");
						if(fullName!=null) {
							String newFullName=fullName.replaceAll("\\s", "");
							if(newLine.indexOf(newFullName)!=-1) {
								this.addField(i,"fatherHusbandName",fullName,results);
								found=true;
							}
						}
					}
				}

			}
			if(!found) {
				//this.addField(proofInformation.getStartPage(),"fatherHusbandName","Not found",results);
			}
		}

	private void addField(int i, String fieldName, String value,List<FieldResult> results) {
		/*FieldResult f=new FieldResult();
		f.setFieldName(fieldName);
		f.setValue(value);
		f.setPageNumber(Integer.toString(i));
		f.setLabel(fieldName +"( as per proof)");
		results.add(f);*/
	}
}
