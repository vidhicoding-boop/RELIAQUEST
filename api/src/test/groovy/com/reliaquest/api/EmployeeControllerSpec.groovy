package com.reliaquest.api

import com.reliaquest.api.controller.EmployeeController
import spock.lang.Specification
import spock.lang.Stepwise

@Stepwise
class EmployeeControllerSpec extends Specification {

    def controller = new EmployeeController()

    def "all employees returns OK or service not found"() {
        when:
        def resp = controller.getAllEmployees()

        then:
        resp != null
        resp.statusCode.value() in [200, 503]
        resp.body != null
    }

    def "highest salary returns non-negative"() {
        when:
        def resp = controller.getHighestSalaryOfEmployees()

        then:
        resp != null
        resp.statusCode.value() == 200
        resp.body >= 0
    }

    def "retry on rate limit best-effort"() {
        when:
        def resp = controller.getAllEmployees()

        then:
        resp != null
        resp.statusCode.value() in [200, 503]
    }
}


