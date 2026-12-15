package com.secmark.scrapper.api.vo;

import org.w3c.dom.Attr;
import org.w3c.dom.NamedNodeMap;

import java.util.ArrayList;
import java.util.List;

public class Field {
	private String name;

	private String engine;
	private String fieldType;
	private String splitCharacter;
	private String splitCharPositions;
	private String valueOptions;
	private String fieldMapped;
	private String fieldRole;
	private String outputGroup;
	private String outputField;
	private String outputName;
	private String operation;
	private String sourceFields;
	private String separator;
	private String outputTransform;
	private String fallbackValueField;
	private String fallbackPages;
	private boolean outputEnabled = true;

	private List<Rule> rules;

	public Field() {

	}

	public Field(NamedNodeMap attributes) {
		this.populateFieldAttributes(attributes);
	}

	/**
	 * @return the name
	 */
	public String getName() {
		return name;
	}

	/**
	 * @param name
	 *            the name to set
	 */
	public void setName(String name) {
		this.name = name;
	}

	/**
	 * @return the engine
	 */
	public String getEngine() {
		return engine;
	}

	/**
	 * @param engine
	 *            the engine to set
	 */
	public void setEngine(String engine) {
		this.engine = engine;
	}

	/**
	 * @return the rules
	 */
	public List<Rule> getRules() {
		if (rules == null) {
			rules = new ArrayList<Rule>();
		}
		return rules;
	}

	/**
	 * @return the splitCharacter
	 */
	public String getSplitCharacter() {
		return splitCharacter;
	}

	/**
	 * @param splitCharacter
	 *            the splitCharacter to set
	 */
	public void setSplitCharacter(String splitCharacter) {
		this.splitCharacter = splitCharacter;
	}

	/**
	 * @return the fieldType
	 */
	public String getFieldType() {
		if (fieldType == null) {
			fieldType = "TEXT";
		}
		return fieldType;
	}

	/**
	 * @param fieldType
	 *            the fieldType to set
	 */
	public void setFieldType(String fieldType) {
		this.fieldType = fieldType;
	}

	/**
	 * @param rules
	 *            the rules to set
	 */
	public void setRules(List<Rule> rules) {
		this.rules = rules;
	}

	/**
	 * @return the splitCharPositions
	 */
	public String getSplitCharPositions() {
		return splitCharPositions;
	}

	/**
	 * @param splitCharPositions
	 *            the splitCharPositions to set
	 */
	public void setSplitCharPositions(String splitCharPositions) {
		this.splitCharPositions = splitCharPositions;
	}

	/**
	 * @return the valueOptions
	 */
	public String getValueOptions() {
		return valueOptions;
	}

	/**
	 * @param valueOptions
	 *            the valueOptions to set
	 */
	public void setValueOptions(String valueOptions) {
		this.valueOptions = valueOptions;
	}

	/**
	 *
	 * @return
	 */
	public String getFieldMapped() {
		return fieldMapped;
	}

	/**
	 *
	 * @param fieldMapped
	 */
	public void setFieldMapped(String fieldMapped) {
		this.fieldMapped = fieldMapped;
	}

	public String getFieldRole() { return fieldRole == null || fieldRole.isBlank() ? name : fieldRole; }
	public void setFieldRole(String fieldRole) { this.fieldRole = fieldRole; }
	public String getOutputGroup() { return outputGroup; }
	public void setOutputGroup(String outputGroup) { this.outputGroup = outputGroup; }
	public String getOutputField() { return outputField; }
	public void setOutputField(String outputField) { this.outputField = outputField; }
	public String getOutputName() { return outputName; }
	public void setOutputName(String outputName) { this.outputName = outputName; }
	public String getOperation() { return operation; }
	public void setOperation(String operation) { this.operation = operation; }
	public String getSourceFields() { return sourceFields; }
	public void setSourceFields(String sourceFields) { this.sourceFields = sourceFields; }
	public String getSeparator() { return separator; }
	public void setSeparator(String separator) { this.separator = separator; }
	public String getOutputTransform() { return outputTransform; }
	public void setOutputTransform(String outputTransform) { this.outputTransform = outputTransform; }
	public String getFallbackValueField() { return fallbackValueField; }
	public void setFallbackValueField(String fallbackValueField) { this.fallbackValueField = fallbackValueField; }
	public String getFallbackPages() { return fallbackPages; }
	public void setFallbackPages(String fallbackPages) { this.fallbackPages = fallbackPages; }
	public boolean isOutputEnabled() { return outputEnabled; }
	public void setOutputEnabled(boolean outputEnabled) { this.outputEnabled = outputEnabled; }

	private void populateFieldAttributes(NamedNodeMap attributes) {
		for (int i = 0; i < attributes.getLength(); i++) {
			Attr attr = (Attr) attributes.item(i);

			String attrName = attr.getNodeName();
			String attrValue = attr.getNodeValue();

			switch (attrName) {
				case "engine":
					this.setEngine(attrValue);
					break;
				case "fieldType":
					this.setFieldType(attrValue);
					break;
				case "splitCharacter":
					this.setSplitCharacter(attrValue);
					break;
				case "valueOptions":
					this.setValueOptions(attrValue);
					break;
				case "splitCharPositions":
					this.setSplitCharPositions(attrValue);
					break;
				case "name":
					this.setName(attrValue);
					break;
				case "fieldMapped":
					this.setFieldMapped(attrValue);
					break;
				case "fieldRole":
					this.setFieldRole(attrValue);
					break;
				case "outputGroup":
					this.setOutputGroup(attrValue);
					break;
				case "outputField":
					this.setOutputField(attrValue);
					break;
				case "outputName":
					this.setOutputName(attrValue);
					break;
				case "operation":
					this.setOperation(attrValue);
					break;
				case "sourceFields":
					this.setSourceFields(attrValue);
					break;
				case "separator":
					this.setSeparator(attrValue);
					break;
				case "outputTransform":
					this.setOutputTransform(attrValue);
					break;
				case "fallbackValueField":
					this.setFallbackValueField(attrValue);
					break;
				case "fallbackPages":
					this.setFallbackPages(attrValue);
					break;
				case "output":
					this.setOutputEnabled(!"false".equalsIgnoreCase(attrValue));
					break;
			}
		}
	}

}
