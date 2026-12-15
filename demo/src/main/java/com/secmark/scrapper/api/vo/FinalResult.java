package com.secmark.scrapper.api.vo;

import java.util.Date;

public class FinalResult {
	String result;
	private String filename;
	private String clientDataId;
	
	/**
	 * @return the result
	 */
	public String getResult() {
		return result;
	}
	/**
	 * @param result the result to set
	 */
	public void setResult(String result) {
		this.result = result;
	}
	/**
	 * @return the clientDataId
	 */
	public String getClientDataId() {
		return clientDataId;
	}
	/**
	 * @param clientDataId the clientDataId to set
	 */
	public void setClientDataId(String clientDataId) {
		this.clientDataId = clientDataId;
	}
	/**
	 * @return the filename
	 */
	public String getFilename() {
		return filename;
	}
	/**
	 * @param filename the filename to set
	 */
	public void setFilename(String filename) {
		this.filename = filename;
	}


}
