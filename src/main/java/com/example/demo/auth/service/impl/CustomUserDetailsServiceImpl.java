package com.example.demo.auth.service.impl;

import com.example.demo.auth.security.CustomUserDetails;
import com.example.demo.auth.service.CustomUserDetailsService;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserService;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomUserDetailsServiceImpl implements CustomUserDetailsService {

    private final UserService userService;

    public CustomUserDetailsServiceImpl(UserService userService) {
        this.userService = userService;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        try {
            User user = userService.getUserEntity(username);
            return new CustomUserDetails(user);
        } catch (ResourceNotFoundException exception) {
            throw new UsernameNotFoundException("User not found", exception);
        }
    }
}
