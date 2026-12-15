package com.secmark.scrapper.api.util;

public  enum StatusEnum {
	
	UPLOADED ("UPLOADED"),FIRST_REMINDER ("FIRST_REMINDER"),SECOND_REMINDER ("SECOND_REMINDER"),COMPLETED("COMPLETED"),EXPIRED("EXPIRED");
	
	private String status;
	
	private StatusEnum(String status) {
		this.status=status;
	}

	/**
	 * @return the status
	 */
	public String getStatus() {
		return status;
	}
	
	
}