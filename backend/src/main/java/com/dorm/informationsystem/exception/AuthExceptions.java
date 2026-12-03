package com.dorm.informationsystem.exception;

public class AuthExceptions {

    public static class InvalidCredentials extends RuntimeException {
        public InvalidCredentials() {
            super("Incorrect email or password.");
        }
    }

    public static class AccessEnded extends RuntimeException {
        public AccessEnded() {
            super("Your access has ended because you have no current contract. Please contact the dorm office.");
        }
    }
}