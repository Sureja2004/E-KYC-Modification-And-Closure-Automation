package com.secmark.scrapper.api.vo;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class PdfScrapperResult {

	List<FieldResult> fieldResults;
	int totalPages;
	private int physicalSignaturePage;
	private boolean kraVerified;
	private boolean pennyDrop;
	private boolean pennyDropVerified;
	private int panCardPageNumber;
	private int photoPageNumber;
	private int adharCardPageNumber;
	private Date startDate;
	private Date endDate;
	private long processingTime;
	private String errorMessage;
	private String templateName;
	private List<Integer> kraVerifiedPages;
	private boolean correspondanceAddressSameAsPermanent;

	public boolean isCorrespondanceAddressSameAsPermanent() {
		return correspondanceAddressSameAsPermanent;
	}

	public void setCorrespondanceAddressSameAsPermanent(boolean correspondanceAddressSameAsPermanent) {
		this.correspondanceAddressSameAsPermanent = correspondanceAddressSameAsPermanent;
	}

	public String getTemplateName() {
		return templateName;
	}

	public void setTemplateName(String templateName) {
		this.templateName = templateName;
	}

	/**
	 * @return the fieldResults
	 */
	public List<FieldResult> getFieldResults() {
		return fieldResults;
	}
	/**
	 * @param fieldResults the fieldResults to set
	 */
	public void setFieldResults(List<FieldResult> fieldResults) {
		this.fieldResults = fieldResults;
	}
	/**
	 * @return the totalPages
	 */
	public int getTotalPages() {
		return totalPages;
	}
	/**
	 * @param totalPages the totalPages to set
	 */
	public void setTotalPages(int totalPages) {
		this.totalPages = totalPages;
	}
	/**
	 * @return the physicalSignaturePage
	 */
	public int getPhysicalSignaturePage() {
		return physicalSignaturePage;
	}
	/**
	 * @param physicalSignaturePage the physicalSignaturePage to set
	 */
	public void setPhysicalSignaturePage(int physicalSignaturePage) {
		this.physicalSignaturePage = physicalSignaturePage;
	}
	/**
	 * @return the kraVerified
	 */
	public boolean isKraVerified() {
		return kraVerified;
	}
	/**
	 * @param kraVerified the kraVerified to set
	 */
	public void setKraVerified(boolean kraVerified) {
		this.kraVerified = kraVerified;
	}
	/**
	 * @return the panCardPageNumber
	 */
	public int getPanCardPageNumber() {
		return panCardPageNumber;
	}
	/**
	 * @param panCardPageNumber the panCardPageNumber to set
	 */
	public void setPanCardPageNumber(int panCardPageNumber) {
		this.panCardPageNumber = panCardPageNumber;
	}
	/**
	 * @return the adharCardPageNumber
	 */
	public int getAdharCardPageNumber() {
		return adharCardPageNumber;
	}
	/**
	 * @param adharCardPageNumber the adharCardPageNumber to set
	 */
	public void setAdharCardPageNumber(int adharCardPageNumber) {
		this.adharCardPageNumber = adharCardPageNumber;
	}
	public Date getStartDate() {
		return startDate;
	}
	public void setStartDate(Date startDate) {
		this.startDate = startDate;
	}
	public Date getEndDate() {
		return endDate;
	}
	public void setEndDate(Date endDate) {
		this.endDate = endDate;
	}
	public long getProcessingTime() {
		return processingTime;
	}
	public void setProcessingTime(long processingTime) {
		this.processingTime = processingTime;
	}
	public String getErrorMessage() {
		return errorMessage;
	}
	public void setErrorMessage(String errorMessage) {
		this.errorMessage = errorMessage;
	}
	public int getPhotoPageNumber() {
		return photoPageNumber;
	}
	public void setPhotoPageNumber(int photoPageNumber) {
		this.photoPageNumber = photoPageNumber;
	}
	public List<Integer> getKraVerifiedPages() {
		return kraVerifiedPages;
	}
	public void addKraVerifiedPageNumber(int pageNumber) {
		if(kraVerifiedPages==null) {
			this.kraVerifiedPages=new ArrayList<Integer>();
		}
		this.kraVerifiedPages .add(pageNumber);
	}

	public boolean isPennyDrop() {
		return pennyDrop;
	}

	public void setPennyDrop(boolean pennyDrop) {
		this.pennyDrop = pennyDrop;
	}

	public boolean isPennyDropVerified() {
		return pennyDropVerified;
	}

	public void setPennyDropVerified(boolean pennyDropVerified) {
		this.pennyDropVerified = pennyDropVerified;
	}
}
