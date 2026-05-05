package com.example.authexample.user

class DuplicateEmailException(val email: String) :
    RuntimeException("Email already used: $email")

class InvalidCredentialsException :
    RuntimeException("Invalid credentials")
