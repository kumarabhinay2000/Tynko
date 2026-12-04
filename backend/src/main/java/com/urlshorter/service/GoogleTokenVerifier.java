package com.urlshorter.service;

public interface GoogleTokenVerifier {

    GoogleUserInfo verify(String idToken, String expectedClientId);
}
