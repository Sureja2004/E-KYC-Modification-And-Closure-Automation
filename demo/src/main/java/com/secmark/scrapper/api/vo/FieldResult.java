package com.secmark.scrapper.api.vo;

public class FieldResult {

	//which page number it was found
	private String pageNumber;
	//field Name
	private String fieldName;
	//value found
	private String value;
	private String label;
	//engine which was used to find the value
	private String engine;
	// Stable template identity used by the output layer when the XML field name changes.
	private String fieldRole;
	private String outputGroup;
	private String outputField;
	private String outputName;
	private String extractionType;
	private boolean outputEnabled = true;
	private String outputTransform;
	private String fallbackValueField;
	private String fallbackPages;
	/**
	 * @return the pageNumber
	 */
	public String getPageNumber() {
		return pageNumber;
	}
	/**
	 * @param pageNumber the pageNumber to set
	 */
	public void setPageNumber(String pageNumber) {
		this.pageNumber = pageNumber;
	}
	/**
	 * @return the fieldName
	 */
	public String getFieldName() {
		return fieldName;
	}
	/**
	 * @param fieldName the fieldName to set
	 */
	public void setFieldName(String fieldName) {
		this.fieldName = fieldName;
	}
	/**
	 * @return the value
	 */
	public String getValue() {
		return value;
	}
	/**
	 * @param value the value to set
	 */
	public void setValue(String value) {
		this.value = value;
	}
	/**
	 * @return the engine
	 */
	public String getEngine() {
		return engine;
	}
	/**
	 * @param engine the engine to set
	 */
	public void setEngine(String engine) {
		this.engine = engine;
	}
	
	public String getLabel() {
		return label;
	}
	public void setLabel(String label) {
		this.label = label;
	}
	public String getFieldRole() { return fieldRole == null || fieldRole.isBlank() ? fieldName : fieldRole; }
	public void setFieldRole(String fieldRole) { this.fieldRole = fieldRole; }
	public String getOutputGroup() { return outputGroup; }
	public void setOutputGroup(String outputGroup) { this.outputGroup = outputGroup; }
	public String getOutputField() { return outputField; }
	public void setOutputField(String outputField) { this.outputField = outputField; }
	public String getOutputName() { return outputName; }
	public void setOutputName(String outputName) { this.outputName = outputName; }
	public String getExtractionType() { return extractionType; }
	public void setExtractionType(String extractionType) { this.extractionType = extractionType; }
	public boolean isOutputEnabled() { return outputEnabled; }
	public void setOutputEnabled(boolean outputEnabled) { this.outputEnabled = outputEnabled; }
	public String getOutputTransform() { return outputTransform; }
	public void setOutputTransform(String outputTransform) { this.outputTransform = outputTransform; }
	public String getFallbackValueField() { return fallbackValueField; }
	public void setFallbackValueField(String fallbackValueField) { this.fallbackValueField = fallbackValueField; }
	public String getFallbackPages() { return fallbackPages; }
	public void setFallbackPages(String fallbackPages) { this.fallbackPages = fallbackPages; }
	/* (non-Javadoc)
	 * @see java.lang.Object#toString()
	 */
	@Override
	public String toString() {
		return "FieldResult [pageNumber=" + pageNumber + ", fieldName=" + fieldName + ", value=" + value + ", engine="
				+ engine + "]";
	}
	
	
	
}
