package pl.com.possystem.controller;


import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pl.com.possystem.entity.User;
import pl.com.possystem.exception.UserException;
import pl.com.possystem.mapper.UserMapper;
import pl.com.possystem.mapper.UserProfileMapper;
import pl.com.possystem.payload.dto.UserProfileDTO;
import pl.com.possystem.payload.dto.UserProfileUpdateRequest;
import pl.com.possystem.payload.dto.UserDTO;
import pl.com.possystem.service.UserService;
import pl.com.possystem.service.TenantAccess;

import java.util.Objects;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final TenantAccess tenantAccess;


    @GetMapping("profile")
    public ResponseEntity<UserProfileDTO> getUserProfile() throws UserException {
        return ResponseEntity.ok(UserProfileMapper.toDTO(userService.getCurrentUser()));
    }

    @PutMapping("profile")
    public ResponseEntity<UserProfileDTO> updateUserProfile(
            @Valid @RequestBody UserProfileUpdateRequest request) throws UserException {
        return ResponseEntity.ok(UserProfileMapper.toDTO(userService.updateCurrentUserProfile(request)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserDTO> getUserById(@RequestHeader("Authorization") String jwt, @PathVariable Long id) throws UserException {

        User actor = userService.getUserFromJwt(jwt);
        User user = userService.getUserById(id);
        if (user == null) {
            throw new jakarta.persistence.EntityNotFoundException("User not found");
        }
        if (!Objects.equals(actor.getId(), user.getId())) {
            tenantAccess.requireUserAccess(actor, user);
        }
        return ResponseEntity.ok(UserMapper.toDTO(user));
    }


}
