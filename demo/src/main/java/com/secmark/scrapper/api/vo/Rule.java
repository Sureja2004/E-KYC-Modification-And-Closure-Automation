package com.secmark.scrapper.api.vo;

import org.w3c.dom.Attr;
import org.w3c.dom.NamedNodeMap;

public class Rule {
	private String type;
	private String expression;
	private String textOne;
	private String textTwo;
	private String line;
	private String pageNumber;
	private String signatureIndex;
	private boolean matchSignaturePurpose;
	private boolean bottomSignature;
	private boolean signatureAppearanceName;

	public boolean isMatchSignaturePurpose() { return matchSignaturePurpose; }
	public boolean isBottomSignature() { return bottomSignature; }
	public boolean isSignatureAppearanceName() { return signatureAppearanceName; }
	private String removeChars;
	private String findCharacter;
	private String actualValue;
	private String label;
	private String ignoreIfBlank;
	private String verifyText;
	private String splitValuesBy;
	private String sanitize;
	private String totalLinesToRead;
	private String matches;
	private String extractRegexText;
	private String fieldValueToUse;
	private String tableIndex;
	private String tabulaAlgorithm;
	private String rowIndex;
	private String cellIndex;
	private String hintText;
	private String preserveCellLines;
	private String cellRegionHeight;
	private String cellIndexEnd;
	private String cellRegionXOffset;
	private String cellRegionYOffset;
	private String cellRegionWidth;

	public String getPreserveCellLines() { return preserveCellLines; }
	public void setPreserveCellLines(String preserveCellLines) { this.preserveCellLines = preserveCellLines; }
	public String getCellRegionHeight() { return cellRegionHeight; }
	public void setCellRegionHeight(String cellRegionHeight) { this.cellRegionHeight = cellRegionHeight; }
	public String getCellIndexEnd() { return cellIndexEnd; }
	public void setCellIndexEnd(String cellIndexEnd) { this.cellIndexEnd = cellIndexEnd; }
	public String getCellRegionXOffset() { return cellRegionXOffset; }
	public void setCellRegionXOffset(String cellRegionXOffset) { this.cellRegionXOffset = cellRegionXOffset; }
	public String getCellRegionYOffset() { return cellRegionYOffset; }
	public void setCellRegionYOffset(String cellRegionYOffset) { this.cellRegionYOffset = cellRegionYOffset; }
	public String getCellRegionWidth() { return cellRegionWidth; }
	public void setCellRegionWidth(String cellRegionWidth) { this.cellRegionWidth = cellRegionWidth; }
	
	public String getHintText() {
		return hintText;
	}

	public void setHintText(String hintText) {
		this.hintText = hintText;
	}

	public String getTableIndex() {
		return tableIndex;
	}

	public void setTableIndex(String tableIndex) {
		this.tableIndex = tableIndex;
	}

	public String getTabulaAlgorithm() { return tabulaAlgorithm; }
	public void setTabulaAlgorithm(String tabulaAlgorithm) { this.tabulaAlgorithm = tabulaAlgorithm; }
	
	public String getRowIndex() {
		return rowIndex;
	}

	public void setRowIndex(String rowIndex) {
		this.rowIndex = rowIndex;
	}

	public String getCellIndex() {
		return cellIndex;
	}

	public void setCellIndex(String cellIndex) {
		this.cellIndex = cellIndex;
	}

	public String getRemovePreceedingChars() {
		return removePreceedingChars;
	}

	public void setRemovePreceedingChars(String removePreceedingChars) {
		this.removePreceedingChars = removePreceedingChars;
	}

	private String removePreceedingChars;

	public Rule() {

	}

    public Rule(NamedNodeMap attributes) {
		this.populateRuleAttributes(attributes);
    }

    /**
	 * @return the type
	 */
	public String getType() {
		return type;
	}
	/**
	 * @param type the type to set
	 */
	public void setType(String type) {
		this.type = type;
	}
	/**
	 * @return the expression
	 */
	public String getExpression() {
		return expression;
	}
	/**
	 * @param expression the expression to set
	 */
	public void setExpression(String expression) {
		this.expression = expression;
	}

	/**
	 * @return the textOne
	 */
	public String getTextOne() {
		return textOne;
	}
	/**
	 * @param textOne the textOne to set
	 */
	public void setTextOne(String textOne) {
		this.textOne = textOne;
	}
	/**
	 * @return the textTwo
	 */
	public String getTextTwo() {
		return textTwo;
	}
	/**
	 * @param textTwo the textTwo to set
	 */
	public void setTextTwo(String textTwo) {
		this.textTwo = textTwo;
	}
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

	public String getSignatureIndex() { return signatureIndex; }
	public void setSignatureIndex(String signatureIndex) { this.signatureIndex = signatureIndex; }

	/**
	 * @return the removeChars
	 */
	public String getRemoveChars() {
		return removeChars;
	}
	/**
	 * @param removeChars the removeChars to set
	 */
	public void setRemoveChars(String removeChars) {
		this.removeChars = removeChars;
	}

	/**
	 * @return the findCharacter
	 */
	public String getFindCharacter() {
		return findCharacter;
	}
	/**
	 * @param findCharacter the findCharacter to set
	 */
	public void setFindCharacter(String findCharacter) {
		this.findCharacter = findCharacter;
	}
	/**
	 * @return the actualValue
	 */
	public String getActualValue() {
		return actualValue;
	}
	/**
	 * @param actualValue the actualValue to set
	 */
	public void setActualValue(String actualValue) {
		this.actualValue = actualValue;
	}

	public String getLine() {
		return line;
	}
	public void setLine(String line) {
		this.line = line;
	}

	public String getLabel() {
		return label;
	}
	public void setLabel(String label) {
		this.label = label;
	}

	public String getIgnoreIfBlank() {
		return ignoreIfBlank;
	}
	public void setIgnoreIfBlank(String ignoreIfBlank) {
		this.ignoreIfBlank = ignoreIfBlank;
	}

	public String getVerifyText() {
		return verifyText;
	}
	public void setVerifyText(String verifyText) {
		this.verifyText = verifyText;
	}

	public String getSplitValuesBy() {
		return splitValuesBy;
	}
	public void setSplitValuesBy(String splitValuesBy) {
		this.splitValuesBy = splitValuesBy;
	}


	public String getSanitize() {
		return sanitize;
	}
	public void setSanitize(String sanitize) {
		this.sanitize = sanitize;
	}

	public String getTotalLinesToRead() {
		return totalLinesToRead;
	}
	public void setTotalLinesToRead(String totalLinesToRead) {
		this.totalLinesToRead = totalLinesToRead;
	}

	public String getMatches() {
		return matches;
	}
	public void setMatches(String matches) {
		this.matches = matches;
	}

	public String getExtractRegexText() {
		return extractRegexText;
	}

	public void setExtractRegexText(String extractRegexText) {
		this.extractRegexText = extractRegexText;
	}

	public String getFieldValueToUse() {
		return fieldValueToUse;
	}

	public void setFieldValueToUse(String fieldValueToUse) {
		this.fieldValueToUse = fieldValueToUse;
	}

	/* (non-Javadoc)
	 * @see java.lang.Object#toString()
	 */
	@Override
	public String toString() {
		return "Rule [type=" + type + ", expression=" + expression + ", textOne=" + textOne + ", textTwo=" + textTwo
				+ ", pageNumber=" + pageNumber + "]";
	}

	private void populateRuleAttributes(NamedNodeMap attributes) {
		for (int j = 0; j < attributes.getLength(); j++) {
			Attr attr = (Attr) attributes.item(j);

			String attrName = attr.getNodeName();
			String attrValue = attr.getNodeValue();

			switch (attrName) {
				case "expression":
					this.setExpression(attrValue);
					break;
				case "type":
					this.setType(attrValue);
					break;
				case "pageNumber":
					this.setPageNumber(attrValue);
					break;
				case "signatureIndex":
					this.setSignatureIndex(attrValue);
					break;
				case "matchSignaturePurpose":
					this.matchSignaturePurpose = Boolean.parseBoolean(attrValue);
					break;
				case "bottomSignature":
					this.bottomSignature = Boolean.parseBoolean(attrValue);
					break;
				case "signatureAppearanceName":
					this.signatureAppearanceName = Boolean.parseBoolean(attrValue);
					break;
				case "textOne":
					this.setTextOne(attrValue);
					break;
				case "findCharacter":
					this.setFindCharacter(attrValue);
					break;
				case "actualValue":
					this.setActualValue(attrValue);
					break;
				case "textTwo":
					this.setTextTwo(attrValue);
					break;
				case "totalLinesToRead":
					this.setTotalLinesToRead(attrValue);
					break;
				case "matches":
					this.setMatches(attrValue);
					break;
				case "splitValuesBy":
					this.setSplitValuesBy(attrValue);
					break;
				case "line":
					this.setLine(attrValue);
					break;
				case "label":
					this.setLabel(attrValue);
					break;
				case "ignoreIfBlank":
					this.setIgnoreIfBlank(attrValue);
					break;
				case "verifyText":
					this.setVerifyText(attrValue);
					break;
				case "sanitize":
					this.setSanitize(attrValue);
					break;
				case "removeChars":
					this.setRemoveChars(attrValue);
					break;
				case "extractRegexText":
					this.setExtractRegexText(attrValue);
					break;
				case "fieldValueToUse":
					this.setFieldValueToUse(attrValue);
					break;
				case "removePreceedingChars":
					this.setRemovePreceedingChars(attrValue);
					break;
				case "rowIndex":
					this.setRowIndex(attrValue);
					break;
				case "cellIndex":
					this.setCellIndex(attrValue);
					break;
				case "tableIndex":
					this.setTableIndex(attrValue);
					break;
				case "tabulaAlgorithm":
					this.setTabulaAlgorithm(attrValue);
					break;
				case "hintText":
					this.setHintText(attrValue);
					break;
				case "preserveCellLines":
					this.setPreserveCellLines(attrValue);
					break;
				case "cellRegionHeight":
					this.setCellRegionHeight(attrValue);
					break;
				case "cellIndexEnd":
					this.setCellIndexEnd(attrValue);
					break;
				case "cellRegionXOffset":
					this.setCellRegionXOffset(attrValue);
					break;
				case "cellRegionYOffset":
					this.setCellRegionYOffset(attrValue);
					break;
				case "cellRegionWidth":
					this.setCellRegionWidth(attrValue);
					break;
			}
		}
	}

}
