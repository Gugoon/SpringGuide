package com.example.hellospring

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
class HelloController {

    @GetMapping("/")
    fun root(): String = "It works!"

    @GetMapping("/hello")
    fun hello(@RequestParam(defaultValue = "world") name: String): String =
        "Hello, $name!"

    @GetMapping("/api/echo")
    fun echo(@RequestParam message: String): EchoResponse =
        EchoResponse(message = message, length = message.length)
}

data class EchoResponse(val message: String, val length: Int)
