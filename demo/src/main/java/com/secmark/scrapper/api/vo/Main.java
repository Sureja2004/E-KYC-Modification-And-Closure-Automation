package com.secmark.scrapper.api.vo;

public class Main {

	public static void main(String[] args) {
		String s="DOB  22/09/0";
		String newStr=s.replaceAll("[^\\d.]", "");
		System.out.println(newStr);
		
	}
}
