package com.secmark.scrapper.api.util;

public enum EngineTypeEnum {
	ITEXT("itext"),OCRAPI("ocrApi");
	private String engine;
	
	EngineTypeEnum(String engine){
		
		this.engine=engine;
	}
	
	public String getEngine() {
		return this.engine;
	}
}
