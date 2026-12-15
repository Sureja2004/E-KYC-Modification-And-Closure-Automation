package com.secmark.scrapper.api.vo;

/**
 * This clas will tell from which page number does the proof start
 * @author vyankatesh.deshmukh
 *
 */
public class ProofInformationVO {

	private int startPage;
	private int endPage;
	public int getStartPage() {
		return startPage;
	}
	public void setStartPage(int startPage) {
		this.startPage = startPage;
	}
	public int getEndPage() {
		return endPage;
	}
	public void setEndPage(int endPage) {
		this.endPage = endPage;
	}
	@Override
	public String toString() {
		return "ProofInformationVO [startPage=" + startPage + ", endPage=" + endPage + "]";
	}
	
	
	
}
