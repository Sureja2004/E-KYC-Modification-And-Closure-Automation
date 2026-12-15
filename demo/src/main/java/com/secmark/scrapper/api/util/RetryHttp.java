package com.secmark.scrapper.api.util;


import org.springframework.http.HttpEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.retry.RetryCallback;
import org.springframework.retry.RetryContext;
import org.springframework.retry.backoff.FixedBackOffPolicy;
import org.springframework.retry.backoff.Sleeper;
import org.springframework.retry.policy.SimpleRetryPolicy;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

public class RetryHttp {

    public String ocrData(String url,HttpEntity<Map> request) {
        RetryTemplate retryTemplate = new RetryTemplate();
        final SimpleRetryPolicy retryPolicy = new SimpleRetryPolicy();
        retryPolicy.setMaxAttempts(5);
        retryTemplate.setRetryPolicy(retryPolicy);
        Sleeper sleeper = new Sleeper() {
            private long timeToSleep = 0;
            @Override
            public void sleep(long timeout) throws InterruptedException {
                if (timeToSleep ==0) {
                    timeToSleep = timeout;
                } else {
                    timeToSleep = (long) (timeToSleep * Math.E);
                }
                Thread.sleep(timeToSleep);
            }
        };
        FixedBackOffPolicy backOffPolicy = new FixedBackOffPolicy().withSleeper(sleeper);
        retryTemplate.setBackOffPolicy(backOffPolicy);
        String ocrResult=retryTemplate.execute(new RetryCallback<String, ResourceAccessException>() {
            @Override
            public String doWithRetry(RetryContext retryContext) throws ResourceAccessException {
                ResponseEntity<String> responseEntity = new RestTemplate().postForEntity(url, request, String.class);
                return responseEntity.getBody();
            }
        });
        return ocrResult;
    }
}

