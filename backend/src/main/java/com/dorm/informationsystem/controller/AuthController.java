package com.dorm.informationsystem.controller;

import com.dorm.informationsystem.dto.AuthDtos.*;
import com.dorm.informationsystem.security.AuthCookieService;
import com.dorm.informationsystem.security.AuthUser;
import com.dorm.informationsystem.service.AuthService;
import com.dorm.informationsystem.service.AuthService.LoginResult;
import com.dorm.informationsystem.service.InvitationService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final InvitationService invitationService;
    private final AuthCookieService cookies;

    @PostMapping("/login")
    public SessionInfo login(@Valid @RequestBody LoginRequest body, HttpServletResponse response) {
        LoginResult result = authService.login(body.email(), body.password());
        cookies.write(response, result.token());
        return authService.sessionInfo(result.user());}

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal AuthUser user, HttpServletResponse response) {
        if (user != null) authService.logout(user.id()); // the old token stops working at once
        cookies.clear(response);
        return ResponseEntity.noContent().build();}

    @GetMapping("/me")
    public SessionInfo me(@AuthenticationPrincipal AuthUser user) {
        return authService.sessionInfo(user.id());
    }

    @PostMapping("/password")
    public SessionInfo changePassword(@AuthenticationPrincipal AuthUser user,
                                      @Valid @RequestBody ChangePasswordRequest body,
                                      HttpServletResponse response) {
        LoginResult result = authService.changePassword(user.id(), body.currentPassword(), body.newPassword());
        cookies.write(response, result.token());
        return authService.sessionInfo(result.user());
    }

    // The token travels in the POST body, not in the URL (so it never ends up in logs or browser history)
    @PostMapping("/invitations/check")
    public InviteInfo checkInvitation(@Valid @RequestBody TokenRequest body) {
        return invitationService.check(body.token());
    }

    /*Activating an account never continues an existing session. The browser may still hold the cookie of another user (e.g. the manager created the student in the same browser), so it is cleared here and the student signs in with their own credentials on the login page.
     */
    @PostMapping("/invitations/accept")
    public ResponseEntity<Void> acceptInvitation(@Valid @RequestBody AcceptInviteRequest body,
                                                 HttpServletResponse response) {
        invitationService.accept(body.token(), body.password());
        cookies.clear(response);
        return ResponseEntity.noContent().build();
    }
}