package com.aiinterviewer.service;

import com.aiinterviewer.dto.AuthRequest;
import com.aiinterviewer.dto.AuthResponse;
import com.aiinterviewer.dto.RegisterRequest;
import com.aiinterviewer.model.User;
import com.aiinterviewer.repository.UserRepository;
import com.aiinterviewer.security.JwtUtil;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager, JwtUtil jwtUtil) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtUtil = jwtUtil;
    }

    public AuthResponse register(RegisterRequest request) {
        System.out.println("Registering user: " + request.getEmail());
        if (userRepository.existsByEmail(request.getEmail())) {
            System.out.println("Email already exists: " + request.getEmail());
            throw new IllegalArgumentException("Email already registered");
        }
        try {
            User user = new User();
            user.setEmail(request.getEmail());
            user.setPassword(passwordEncoder.encode(request.getPassword()));
            System.out.println("Saving user to database...");
            userRepository.save(user);
            System.out.println("User saved. Generating token...");

            String token = jwtUtil.generateToken(user.getEmail());
            System.out.println("Token generated successfully.");
            return new AuthResponse(token, user.getEmail());
        } catch (Exception e) {
            System.err.println("Registration failed for " + request.getEmail());
            e.printStackTrace();
            throw e;
        }
    }

    public AuthResponse login(AuthRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword())
        );
        String token = jwtUtil.generateToken(request.getEmail());
        return new AuthResponse(token, request.getEmail());
    }
}
