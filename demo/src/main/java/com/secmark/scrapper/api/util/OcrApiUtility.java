package com.secmark.scrapper.api.util;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Base64;
import java.util.Iterator;

import javax.net.ssl.HttpsURLConnection;

import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

public class OcrApiUtility {
	private static final Logger logger = LoggerFactory.getLogger(OcrApiUtility.class);

	public static String ocrApi2(byte[] proofsPdf) {
		String TAG = "OCR.Space";
		String mLanguage = "eng";
		String mApiKey = "PD8VGSRT5B4X"; //OCRP8465898A (this was used until 15-04-21)  //1d74d3d55188957
		//String mApiKey = "a45d25951288957"; //Free api key added on 28th March, 21. For testing purpose
		String apiKey=System.getenv("OCR_API_KEY");
		if(apiKey!=null){
			mApiKey=apiKey;
		}
		boolean isOverlayRequired = false;
		String result = null;
		try {
			URL url = new URL("https://apipro3.ocr.space/parse/image");
			//URL url = new URL("https://api.ocr.space/parse/image"); // //Free api url added on 28th March, 21. For testing purpose
			HttpsURLConnection con = (HttpsURLConnection) url.openConnection();

			// add request header
			con.setRequestMethod("POST");
			con.setRequestProperty("User-Agent", "Mozilla/5.0");
			con.setRequestProperty("Accept-Language", "en-US,en;q=0.5");

			JSONObject postDataParams = new JSONObject();
			logger.info("apikey : {}",mApiKey);
			postDataParams.put("apikey", mApiKey);
			postDataParams.put("isOverlayRequired", isOverlayRequired);
			// postDataParams.put("url", params[0]);
			String imageStr = Base64.getEncoder().encodeToString(proofsPdf);
			//logger.info("imageStr : {}",imageStr);
			postDataParams.put("base64Image", "data:application/pdf;base64," + imageStr);
			postDataParams.put("language", mLanguage);

			// Send post request
			con.setDoOutput(true);
			DataOutputStream wr = new DataOutputStream(con.getOutputStream());
			wr.writeBytes(getPostDataString(postDataParams));
			wr.flush();
			wr.close();

			BufferedReader in = new BufferedReader(new InputStreamReader(con.getInputStream()));
			String inputLine;
			StringBuilder response = new StringBuilder();

			while ((inputLine = in.readLine()) != null) {
				response.append(inputLine);
			}
			in.close();

			// System.out.println(TAG + response.toString());
			JSONObject jsonData = new JSONObject(String.valueOf(response));
			JSONObject jsonData1;
			// Filter the return values to results and errors
			if (jsonData.has("ParsedResults")) {
				jsonData1 = jsonData.getJSONArray("ParsedResults").getJSONObject(0);
				String parsedText=jsonData1.getString("ParsedText");
				result=(parsedText);
			} else if (jsonData.has("IsErroredOnProcessing") && jsonData.getBoolean("IsErroredOnProcessing")) {
				jsonData1 = jsonData.getJSONArray("IsErroredOnProcessing").getJSONObject(0);
				result=(jsonData1.toString());
			}
			// return jsonData;
		} catch (Exception e) {
			logger.error("Error while calling OCR API", e);
		}
		//	System.out.println(result);
		return result;
	}


	public static String ocrApi(byte[] proofsPdf) {


		String result = null;
		try {

			String url = System.getenv("API_OCR");

			try {

				HttpHeaders headers = new HttpHeaders();
				headers.setContentType(MediaType.APPLICATION_JSON);
				RestTemplate restTemplate=new RestTemplate();

				JSONObject body = new JSONObject();
				String imageStr = Base64.getEncoder().encodeToString(proofsPdf);
				body.put("content", imageStr);

				HttpEntity<String> request = new HttpEntity<String>(body.toString(), headers);
				ResponseEntity<String> response = restTemplate.exchange(url,HttpMethod.POST ,request, String.class);


				if(response.getStatusCodeValue() == 200)
					result=(response.getBody());


			}catch (Exception e) {
				logger.error("Error while calling {} ",e);
			}
			// return jsonData;
		} catch (Exception e) {
			logger.error("Error while calling OCR API", e);
		}

		return result;
	}

	static String getPostDataString(JSONObject params) throws Exception {
		StringBuilder result = new StringBuilder();
		Iterator<String> itr = params.keys();

		boolean first = true;
		while (itr.hasNext()) {
			String key = itr.next();
			Object value = params.get(key);

			if (first)
				first = false;
			else
				result.append("&");

			result.append(URLEncoder.encode(key, "UTF-8"));
			result.append("=");
			result.append(URLEncoder.encode(value.toString(), "UTF-8"));
		}
		return result.toString();
	}

}
