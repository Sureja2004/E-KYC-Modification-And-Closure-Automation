package com.secmark.scrapper.api.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CheckBoxUtils {

    private static ObjectMapper objectMapper = new ObjectMapper();
    private static Map<String, HashMap<String, List<String>>> checkBoxOptions;
    private static Map<String, String> fieldMappings;
    private static List<String> verifiedValueList;

    static {
        try (InputStream optionsInputStream = CheckBoxUtils.class.getResourceAsStream("/checkboxoptions.json");
             InputStream fieldsMappingInputStream = CheckBoxUtils.class.getResourceAsStream("/fieldsMapping.json");
             InputStream verifiedValueListInputStream = CheckBoxUtils.class.getResourceAsStream("/verifiedValueList.json");
        ) {
            checkBoxOptions = objectMapper.readValue(optionsInputStream, HashMap.class);
            fieldMappings = objectMapper.readValue(fieldsMappingInputStream, HashMap.class);
            verifiedValueList = objectMapper.readValue(verifiedValueListInputStream,
                    List.class);
        } catch (IOException e) {
            e.printStackTrace();
        }

    }

    public static HashMap<String, List<String>> getCheckboxOptions(String pageNumber) {
        return checkBoxOptions.get(pageNumber);
    }

    public static String getFieldValueToUse(String fieldKey) {
        return fieldMappings.get(fieldKey);
    }

    public static boolean isVerifiedValue(String value) {
        return verifiedValueList.contains(value);
    }

}
