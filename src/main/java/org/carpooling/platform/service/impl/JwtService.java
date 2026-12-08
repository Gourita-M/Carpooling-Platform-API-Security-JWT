package org.carpooling.platform.service.impl;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    @Value("${jwt.secret}")
    private String secretKey;

    private final long expiration = 43200000;

    public String generateToken(UserDetails userDetailes){

    }
}
