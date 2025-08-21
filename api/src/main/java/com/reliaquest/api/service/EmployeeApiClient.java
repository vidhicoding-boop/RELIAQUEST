package com.reliaquest.api.service;

import com.reliaquest.api.controller.EmployeeController;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.client.RestTemplate;

/**
 * Thin client responsible only for HTTP calls to the mock employee API.
 */
public class EmployeeApiClient {
    private final RestTemplate restTemplate;

    public EmployeeApiClient() {
        this.restTemplate = new RestTemplate();

        // Ensure JSON parsing even with missing/incorrect content type from mock server
        MappingJackson2HttpMessageConverter jsonConverter = new MappingJackson2HttpMessageConverter();
        jsonConverter.setSupportedMediaTypes(List.of(MediaType.APPLICATION_JSON, MediaType.ALL));
        restTemplate.getMessageConverters().add(0, jsonConverter);
    }

    public ResponseEntity<EmployeeController.MockApiResponse<List<EmployeeController.Employee>>> getAll(
            String baseUrl) {
        return restTemplate.exchange(
                baseUrl,
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<
                        EmployeeController.MockApiResponse<List<EmployeeController.Employee>>>() {});
    }

    public ResponseEntity<EmployeeController.MockApiResponse<EmployeeController.Employee>> getById(
            String baseUrl, String id) {
        return restTemplate.exchange(
                baseUrl + "/" + id,
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<EmployeeController.MockApiResponse<EmployeeController.Employee>>() {});
    }

    public ResponseEntity<EmployeeController.MockApiResponse<EmployeeController.Employee>> create(
            String baseUrl, EmployeeController.EmployeeInput input) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<EmployeeController.EmployeeInput> req = new HttpEntity<>(input, headers);
        return restTemplate.exchange(
                baseUrl,
                HttpMethod.POST,
                req,
                new ParameterizedTypeReference<EmployeeController.MockApiResponse<EmployeeController.Employee>>() {});
    }

    public ResponseEntity<EmployeeController.MockApiResponse<Boolean>> deleteByName(String baseUrl, String name) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        Map<String, String> body = new HashMap<>();
        body.put("name", name);
        HttpEntity<Map<String, String>> req = new HttpEntity<>(body, headers);
        return restTemplate.exchange(
                baseUrl,
                HttpMethod.DELETE,
                req,
                new ParameterizedTypeReference<EmployeeController.MockApiResponse<Boolean>>() {});
    }
}
