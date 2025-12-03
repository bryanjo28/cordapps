package com.template.api

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication(scanBasePackages = ["com.template.api", "com.template.api.controller", "com.template.api.config"])
class CordaApiApplication

fun main(args: Array<String>) {
    runApplication<CordaApiApplication>(*args)
}
