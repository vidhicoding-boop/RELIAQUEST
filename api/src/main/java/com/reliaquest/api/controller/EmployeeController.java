package com.reliaquest.api.controller;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.reliaquest.api.service.EmployeeApiClient;
import com.reliaquest.api.service.RetryPolicy;
import jakarta.annotation.PostConstruct;
import java.util.*;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;

@RestController
public class EmployeeController
        implements IEmployeeController<EmployeeController.Employee, EmployeeController.EmployeeInput> {

    private static String MOCK_API_BASE_URL = "http://localhost:8112/api/v1/employee";
    private static final int MAX_RETRIES = 6;
    private static final long DEFAULT_RETRY_DELAY_MS = 30000; // 30 seconds
    private static final long MAX_RETRY_DELAY_MS = 90000; // 90 seconds
    private final RestTemplate restTemplate = new RestTemplate();
    private static final Logger logger = LoggerFactory.getLogger(EmployeeController.class);

    @Value("${mock.api.base-url:http://localhost:8112/api/v1/employee}")
    private String configuredBaseUrl;

    @Value("${mock.api.retry.default-ms:30000}")
    private long configuredDefaultRetryDelayMs;

    @Value("${mock.api.retry.max-ms:90000}")
    private long configuredMaxRetryDelayMs;

    private RetryPolicy retryPolicy;
    private EmployeeApiClient apiClient;

    // POJO for Employee
    public static class Employee {
        public String id;

        @JsonProperty("employee_name")
        public String name;

        @JsonProperty("employee_salary")
        public Integer salary;

        @JsonProperty("employee_age")
        public Integer age;

        @JsonProperty("employee_title")
        public String title;

        @JsonProperty("employee_email")
        public String email;
    }

    public EmployeeController() {
        // Ensure sane defaults for tests that instantiate directly
        this.retryPolicy = new RetryPolicy(MAX_RETRIES, DEFAULT_RETRY_DELAY_MS, MAX_RETRY_DELAY_MS);
        this.apiClient = new EmployeeApiClient();
    }

    @PostConstruct
    public void init() {
        if (configuredBaseUrl != null && !configuredBaseUrl.isEmpty()) {
            MOCK_API_BASE_URL = configuredBaseUrl;
        }
        long defaultDelay = configuredDefaultRetryDelayMs > 0 ? configuredDefaultRetryDelayMs : DEFAULT_RETRY_DELAY_MS;
        long maxDelay = configuredMaxRetryDelayMs > 0 ? configuredMaxRetryDelayMs : MAX_RETRY_DELAY_MS;
        this.retryPolicy = new RetryPolicy(MAX_RETRIES, defaultDelay, maxDelay);
        this.apiClient = new EmployeeApiClient();
    }

    // POJO for Employee creation input
    public static class EmployeeInput {
        public String name;
        public Integer salary;
        public Integer age;
        public String title;
    }

    // POJO for mock API response
    public static class MockApiResponse<T> {
        public T data;
        public String status;
        public String error;
    }

    private long getRetryAfterMs(HttpStatusCodeException ex) {
        String retryAfter =
                ex.getResponseHeaders() != null ? ex.getResponseHeaders().getFirst("Retry-After") : null;
        if (retryAfter != null) {
            try {
                // Retry-After can be seconds or HTTP-date, but server likely uses seconds
                long seconds = Long.parseLong(retryAfter.trim());
                return seconds * 1000;
            } catch (NumberFormatException ignore) {
                logger.warn("Retry-After header not a number: {}", retryAfter);
            }
        }
        // If not present, use a random backoff between 30-90s to match server
        long randomDelay =
                DEFAULT_RETRY_DELAY_MS + (long) (Math.random() * (MAX_RETRY_DELAY_MS - DEFAULT_RETRY_DELAY_MS));
        logger.info("No Retry-After header, using random delay {}ms", randomDelay);
        return randomDelay;
    }

    private <T> ResponseEntity<T> executeWithRetry(RequestExecutor<T> executor, String operation) {
        return retryPolicy.executeWithRetry(executor::execute, operation);
    }

    private interface RequestExecutor<T> {
        ResponseEntity<T> execute();
    }

    @Override
    public ResponseEntity<List<Employee>> getAllEmployees() {
        return executeWithRetry(
                () -> {
                    logger.info("Requesting all employees from mock API");
                    try {
                        ResponseEntity<MockApiResponse<List<Employee>>> resp = apiClient.getAll(MOCK_API_BASE_URL);
                        List<Employee> employees =
                                resp.getBody() != null ? resp.getBody().data : Collections.emptyList();
                        logger.info("Received {} employees", employees.size());
                        return ResponseEntity.ok(employees);
                    } catch (HttpStatusCodeException ex) {
                        logger.warn("HTTP error in getAllEmployees: {} {}", ex.getStatusCode(), ex.getMessage());
                        return ResponseEntity.status(ex.getStatusCode())
                                .headers(ex.getResponseHeaders())
                                .build();
                    } catch (Exception e) {
                        logger.error("Error fetching all employees: {}", e.getMessage());
                        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                                .body(Collections.emptyList());
                    }
                },
                "getAllEmployees");
    }

    @Override
    public ResponseEntity<List<Employee>> getEmployeesByNameSearch(String searchString) {
        logger.info("Searching employees by name: {}", searchString);
        List<Employee> all = getAllEmployees().getBody();
        if (all == null) return ResponseEntity.ok(Collections.emptyList());
        List<Employee> filtered = all.stream()
                .filter(e -> e.name != null && e.name.toLowerCase().contains(searchString.toLowerCase()))
                .collect(Collectors.toList());
        logger.info("Found {} employees matching '{}'", filtered.size(), searchString);
        return ResponseEntity.ok(filtered);
    }

    @Override
    public ResponseEntity<Employee> getEmployeeById(String id) {
        return executeWithRetry(
                () -> {
                    logger.info("Requesting employee by id: {}", id);
                    try {
                        ResponseEntity<MockApiResponse<Employee>> resp = apiClient.getById(MOCK_API_BASE_URL, id);
                        MockApiResponse<Employee> body = resp.getBody();
                        if (body == null || body.data == null) {
                            logger.warn("Employee not found: {}", id);
                            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
                        }
                        logger.info("Employee found: {}", body.data.name);
                        return ResponseEntity.ok(body.data);
                    } catch (HttpStatusCodeException ex) {
                        logger.warn("HTTP error in getEmployeeById: {} {}", ex.getStatusCode(), ex.getMessage());
                        return ResponseEntity.status(ex.getStatusCode())
                                .headers(ex.getResponseHeaders())
                                .build();
                    } catch (Exception e) {
                        logger.error("Error fetching employee by id {}: {}", id, e.getMessage());
                        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
                    }
                },
                "getEmployeeById");
    }

    @Override
    public ResponseEntity<Integer> getHighestSalaryOfEmployees() {
        logger.info("Requesting highest salary among employees");
        List<Employee> all = getAllEmployees().getBody();
        if (all == null || all.isEmpty()) return ResponseEntity.ok(0);
        int max = all.stream()
                .filter(e -> e.salary != null)
                .mapToInt(e -> e.salary)
                .max()
                .orElse(0);
        logger.info("Highest salary is {}", max);
        return ResponseEntity.ok(max);
    }

    @Override
    public ResponseEntity<List<String>> getTopTenHighestEarningEmployeeNames() {
        logger.info("Requesting top 10 highest earning employee names");
        List<Employee> all = getAllEmployees().getBody();
        if (all == null) return ResponseEntity.ok(Collections.emptyList());
        List<String> names = all.stream()
                .sorted((a, b) -> Integer.compare(b.salary != null ? b.salary : 0, a.salary != null ? a.salary : 0))
                .limit(10)
                .map(e -> e.name)
                .collect(Collectors.toList());
        logger.info("Top 10 highest earning employee names: {}", names);
        return ResponseEntity.ok(names);
    }

    @Override
    public ResponseEntity<Employee> createEmployee(EmployeeInput employeeInput) {
        return executeWithRetry(
                () -> {
                    logger.info("Creating employee: {}", employeeInput.name);
                    try {
                        ResponseEntity<MockApiResponse<Employee>> resp =
                                apiClient.create(MOCK_API_BASE_URL, employeeInput);
                        MockApiResponse<Employee> body = resp.getBody();
                        if (body == null || body.data == null) {
                            logger.warn("Failed to create employee: {}", employeeInput.name);
                            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
                        }
                        logger.info("Created employee: {}", body.data.name);
                        return ResponseEntity.ok(body.data);
                    } catch (HttpStatusCodeException ex) {
                        logger.warn("HTTP error in createEmployee: {} {}", ex.getStatusCode(), ex.getMessage());
                        return ResponseEntity.status(ex.getStatusCode())
                                .headers(ex.getResponseHeaders())
                                .build();
                    } catch (Exception e) {
                        logger.error("Error creating employee {}: {}", employeeInput.name, e.getMessage());
                        return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
                    }
                },
                "createEmployee");
    }

    @Override
    public ResponseEntity<String> deleteEmployeeById(String id) {
        logger.info("Deleting employee by id: {}", id);
        Employee emp = getEmployeeById(id).getBody();
        if (emp == null || emp.name == null) {
            logger.warn("Employee not found for deletion: {}", id);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return executeWithRetry(
                () -> {
                    try {
                        ResponseEntity<MockApiResponse<Boolean>> resp =
                                apiClient.deleteByName(MOCK_API_BASE_URL, emp.name);
                        MockApiResponse<Boolean> apiResp = resp.getBody();
                        if (apiResp != null && Boolean.TRUE.equals(apiResp.data)) {
                            logger.info("Deleted employee: {}", emp.name);
                            return ResponseEntity.ok(emp.name);
                        } else {
                            logger.warn("Failed to delete employee: {}", emp.name);
                            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
                        }
                    } catch (HttpStatusCodeException ex) {
                        logger.warn("HTTP error in deleteEmployeeById: {} {}", ex.getStatusCode(), ex.getMessage());
                        return ResponseEntity.status(ex.getStatusCode())
                                .headers(ex.getResponseHeaders())
                                .build();
                    } catch (Exception e) {
                        logger.error("Error deleting employee {}: {}", emp.name, e.getMessage());
                        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                                .build();
                    }
                },
                "deleteEmployeeById");
    }
}
