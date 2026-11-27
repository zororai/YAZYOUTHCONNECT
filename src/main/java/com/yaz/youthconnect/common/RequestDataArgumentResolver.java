package com.yaz.youthconnect.common;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import tools.jackson.databind.ObjectMapper;

/**
 * Fills a {@link RequestData} controller parameter from a JSON, multipart or
 * x-www-form-urlencoded body (like DRF's JSONParser + MultiPartParser + FormParser).
 */
public class RequestDataArgumentResolver implements HandlerMethodArgumentResolver {

    private final ObjectMapper objectMapper;

    public RequestDataArgumentResolver(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return RequestData.class.equals(parameter.getParameterType());
    }

    @Override
    @SuppressWarnings("unchecked")
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) throws IOException {
        HttpServletRequest request = webRequest.getNativeRequest(HttpServletRequest.class);
        if (request == null) {
            return RequestData.empty();
        }
        String contentType = request.getContentType();

        if (contentType != null && contentType.toLowerCase().contains("json")) {
            try (InputStream in = request.getInputStream()) {
                byte[] bytes = in.readAllBytes();
                if (bytes.length == 0) {
                    return RequestData.empty();
                }
                Object parsed;
                try {
                    parsed = objectMapper.readValue(bytes, Object.class);
                } catch (Exception e) {
                    throw ApiException.badRequest("JSON parse error - invalid request body.");
                }
                if (parsed instanceof Map<?, ?> map) {
                    return RequestData.of((Map<String, Object>) map);
                }
                // A top-level JSON array/scalar: expose it under "_body".
                Map<String, Object> wrapper = new LinkedHashMap<>();
                wrapper.put("_body", parsed);
                return RequestData.of(wrapper);
            }
        }

        // multipart/form-data or application/x-www-form-urlencoded
        Map<String, Object> values = new LinkedHashMap<>();
        Map<String, List<String>> multi = new LinkedHashMap<>();
        String query = request.getQueryString();
        request.getParameterMap().forEach((key, arr) -> {
            if (query != null && isOnlyInQuery(query, key) && !isFormBody(contentType)) {
                return;
            }
            values.put(key, arr.length > 0 ? arr[0] : null);
            multi.put(key, new ArrayList<>(Arrays.asList(arr)));
        });

        Map<String, MultipartFile> files = new LinkedHashMap<>();
        if (request instanceof MultipartHttpServletRequest multipart) {
            multipart.getFileMap().forEach(files::put);
        } else if (contentType != null && contentType.startsWith(MediaType.MULTIPART_FORM_DATA_VALUE)) {
            // Request was wrapped; unwrap to find the multipart request.
            MultipartHttpServletRequest mp = webRequest.getNativeRequest(MultipartHttpServletRequest.class);
            if (mp != null) {
                mp.getFileMap().forEach(files::put);
            }
        }
        return new RequestData(values, multi, files);
    }

    private static boolean isFormBody(String contentType) {
        return contentType != null && (contentType.startsWith(MediaType.MULTIPART_FORM_DATA_VALUE)
                || contentType.startsWith(MediaType.APPLICATION_FORM_URLENCODED_VALUE));
    }

    private static boolean isOnlyInQuery(String query, String key) {
        for (String part : query.split("&")) {
            String k = part.contains("=") ? part.substring(0, part.indexOf('=')) : part;
            if (k.equals(key)) {
                return true;
            }
        }
        return false;
    }
}
