package com.reliaquest.api

import com.reliaquest.api.controller.EmployeeController
import spock.lang.Specification

class ApiApplicationSpec extends Specification {

    def "context loads and controller usable"() {
        expect:
        new EmployeeController() != null
    }
}


