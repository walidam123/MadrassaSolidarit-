package com.madrassa.auth.dto;

/** Regle de robustesse partagee : >= 8 caracteres, une minuscule, une majuscule et un chiffre. */
public final class PasswordRules {

    public static final String REGEX = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,100}$";
    public static final String MESSAGE = "doit contenir au moins 8 caracteres, une minuscule, une majuscule et un chiffre";

    private PasswordRules() {
    }
}