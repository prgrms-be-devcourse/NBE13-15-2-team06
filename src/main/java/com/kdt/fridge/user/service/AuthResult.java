package com.kdt.fridge.user.service;

public record AuthResult<T>(T response, String refreshToken) {
}