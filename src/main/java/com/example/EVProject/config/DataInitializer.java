package com.example.EVProject.config;

import com.example.EVProject.model.Role;
import com.example.EVProject.repositories.RoleRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DataInitializer {

    @Bean
    public CommandLineRunner initRoles(RoleRepository roleRepository) {
        return args -> {
            String[] roles = {"ROLE_ADMIN", "ROLE_USER", "ROLE_EVOWNER", "ROLE_SOLAROWNER"};
            
            for (String roleName : roles) {
                if (roleRepository.findByName(roleName).isEmpty()) {
                    Role role = new Role();
                    role.setName(roleName);
                    roleRepository.save(role);
                    System.out.println("Initialized role: " + roleName);
                }
            }
        };
    }
}
