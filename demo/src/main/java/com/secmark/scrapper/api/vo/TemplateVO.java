package com.secmark.scrapper.api.vo;

import org.w3c.dom.Node;

public class TemplateVO {

	private  Node template;
	private String templateName;
	private String proofInfoLastPageText;
	private String mainPageText;
	private int proofInfoPageStartIndex;

	public Node getTemplate() {
		return template;
	}

	public void setTemplate(Node template) {
		this.template = template;
	}

	public String getTemplateName() {
		return templateName;
	}

	public void setTemplateName(String templateName) {
		this.templateName = templateName;
	}

	public String getProofInfoLastPageText() {
		return proofInfoLastPageText;
	}

	public void setProofInfoLastPageText(String proofInfoLastPageText) {
		this.proofInfoLastPageText = proofInfoLastPageText;
	}

	public int getProofInfoPageStartIndex() {
		return proofInfoPageStartIndex;
	}

	public void setProofInfoPageStartIndex(int proofInfoPageStartIndex) {
		this.proofInfoPageStartIndex = proofInfoPageStartIndex;
	}

	public String getMainPageText() {
		return mainPageText;
	}

	public void setMainPageText(String mainPageText) {
		this.mainPageText = mainPageText;
	}
}
