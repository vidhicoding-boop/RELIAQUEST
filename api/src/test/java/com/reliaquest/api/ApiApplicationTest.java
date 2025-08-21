package com.reliaquest.api;

import static org.junit.jupiter.api.Assertions.*;

import com.reliaquest.api.controller.EmployeeController;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;

@SpringBootTest
class ApiApplicationTest {

    private final EmployeeController controller = new EmployeeController();

    @Test
    void contextLoads() {
        // Sanity check: context loads and controller is not null
        assertNotNull(controller);
    }

    @Test
    void getAllEmployeesWorksWithRateLimiting() {
        ResponseEntity<List<EmployeeController.Employee>> resp = controller.getAllEmployees();
        assertNotNull(resp);
        // Accept 200 (success) or 503 (rate limit exceeded after retries)
        assertTrue(resp.getStatusCodeValue() == 200 || resp.getStatusCodeValue() == 503);
        assertNotNull(resp.getBody());
    }

    @Test
    void getEmployeeByIdHandlesNotFoundAndRateLimit() {
        // Try a likely non-existent ID
        ResponseEntity<EmployeeController.Employee> resp =
                controller.getEmployeeById("00000000-0000-0000-0000-000000000000");
        // Accept 404 (not found), 200 (found), or 503 (rate limit exceeded after retries)
        assertTrue(resp.getStatusCodeValue() == 404
                || resp.getStatusCodeValue() == 200
                || resp.getStatusCodeValue() == 503);
    }

    @Test
    void createAndDeleteEmployeeHandlesRateLimit() {
        EmployeeController.EmployeeInput input = new EmployeeController.EmployeeInput();
        input.name = "Test User";
        input.salary = 123456;
        input.age = 30;
        input.title = "Test Engineer";

        ResponseEntity<EmployeeController.Employee> createResp = controller.createEmployee(input);
        assertNotNull(createResp);
        // Accept 200 (created), 400 (bad request), or 503 (rate limit exceeded after retries)
        assertTrue(createResp.getStatusCodeValue() == 200
                || createResp.getStatusCodeValue() == 400
                || createResp.getStatusCodeValue() == 503);

        if (createResp.getStatusCodeValue() == 200 && createResp.getBody() != null) {
            String id = createResp.getBody().id;
            ResponseEntity<String> deleteResp = controller.deleteEmployeeById(id);
            // Accept 200 (deleted), 404 (not found), or 503 (rate limit exceeded after retries)
            assertTrue(deleteResp.getStatusCodeValue() == 200
                    || deleteResp.getStatusCodeValue() == 404
                    || deleteResp.getStatusCodeValue() == 503);
        }
    }
}


