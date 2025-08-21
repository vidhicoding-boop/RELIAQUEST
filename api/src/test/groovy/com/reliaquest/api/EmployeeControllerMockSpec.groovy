package com.reliaquest.api

import com.reliaquest.api.controller.EmployeeController
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import spock.lang.Shared
import spock.lang.Specification

class EmployeeControllerMockSpec extends Specification {

    @Shared MockWebServer mockWebServer
    @Shared EmployeeController controller

    def setupSpec() {
        mockWebServer = new MockWebServer()
        mockWebServer.start()

        controller = new EmployeeController()
        def field = EmployeeController.class.getDeclaredField("MOCK_API_BASE_URL")
        field.setAccessible(true)
        field.set(null, mockWebServer.url("/api/v1/employee").toString())
    }

    def cleanupSpec() {
        mockWebServer.shutdown()
    }

    def "get all employees mocked"() {
        given:
        def body = '{"data":[{"id":"1","employee_name":"Alice","employee_salary":100000,"employee_age":30,"employee_title":"Engineer","employee_email":"alice@company.com"}],"status":"Successfully processed request."}'
        mockWebServer.enqueue(new MockResponse().setBody(body).setResponseCode(200))

        when:
        def resp = controller.getAllEmployees()

        then:
        resp.statusCode.value() == 200
        resp.body.size() == 1
        resp.body.get(0).name == 'Alice'
    }

    def "get employee by id mocked"() {
        given:
        def body = '{"data":{"id":"2","employee_name":"Bob","employee_salary":120000,"employee_age":40,"employee_title":"Manager","employee_email":"bob@company.com"},"status":"Successfully processed request."}'
        mockWebServer.enqueue(new MockResponse().setBody(body).setResponseCode(200))

        when:
        def resp = controller.getEmployeeById('2')

        then:
        resp.statusCode.value() == 200
        resp.body.name == 'Bob'
    }

    def "429 then success mocked"() {
        given:
        mockWebServer.enqueue(new MockResponse().setResponseCode(429).addHeader('Retry-After','1'))
        def body = '{"data":[{"id":"3","employee_name":"Charlie","employee_salary":90000,"employee_age":25,"employee_title":"Analyst","employee_email":"charlie@company.com"}],"status":"Successfully processed request."}'
        mockWebServer.enqueue(new MockResponse().setBody(body).setResponseCode(200))

        when:
        def resp = controller.getAllEmployees()

        then:
        resp.statusCode.value() == 200
        resp.body.get(0).name == 'Charlie'
    }
}


