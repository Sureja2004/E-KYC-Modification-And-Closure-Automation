package com.secmark.scrapper.api.util;

import java.text.SimpleDateFormat;
import java.util.Date;

public class UniqueKeyGenerator {

	//generate unique data
	public static String generateUniqueKey(Date date){
		
	    String unique=null;
		final SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMddHHmmSS");
	    date = new Date();
	    final String today = sdf.format(date);
	     
	    for (int i = 0; i < 1; i++) {  
	        Object obj=Math.round(Math.random() * 89999) + 10000;
	        unique=obj.toString();
	    }
	    
		return today+unique;
	}
}

