package com.medical.platform.service;

import com.medical.platform.dto.AuthResponse;
import com.medical.platform.dto.LoginRequest;
import com.medical.platform.dto.RegisterRequest;
import com.medical.platform.entity.Doctor;
import com.medical.platform.entity.Patient;
import com.medical.platform.entity.Role;
import com.medical.platform.entity.User;
import com.medical.platform.repository.DoctorRepository;
import com.medical.platform.repository.PatientRepository;
import com.medical.platform.repository.UserRepository;
import com.medical.platform.security.JwtService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AuthService {

    static final int MAX_FAILED_ATTEMPTS = 5;
    static final int LOCK_DURATION_MINUTES = 15;

    private final UserRepository userRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final AuditService auditService;
    private final RefreshTokenService refreshTokenService;

    public AuthResponse register(RegisterRequest request, HttpServletRequest httpRequest) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("Un compte existe déjà avec cet email");
        }

        User user = new User();
        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setPhone(request.getPhone());
        user.setRole(request.getRole());
        user.setEnabled(true);

        userRepository.save(user);

        if (request.getRole() == Role.PATIENT) {
            Patient patient = new Patient();
            patient.setUser(user);
            patientRepository.save(patient);
        } else if (request.getRole() == Role.DOCTOR) {
            Doctor doctor = new Doctor();
            doctor.setUser(user);
            doctorRepository.save(doctor);
        }

        auditService.log(user, "REGISTER", "User", "Inscription réussie (rôle : " + request.getRole() + ")", httpRequest);

        return buildResponse(user);
    }

    // Pas de @Transactional ici, volontairement : le compteur d'échecs doit rester
    // enregistré même quand la méthode se termine par une exception (401 ou 423).
    public AuthResponse login(LoginRequest request, HttpServletRequest httpRequest) {
        User user = userRepository.findByEmail(request.getEmail()).orElse(null);

        // 1. Compte verrouillé : on refuse sans même vérifier le mot de passe
        if (user != null && isLocked(user)) {
            auditService.log(user, "LOGIN_BLOCKED", "User",
                    "Tentative de connexion sur un compte verrouillé", httpRequest);
            throw new ResponseStatusException(HttpStatus.LOCKED, lockedMessage(user));
        }

        // 2. Vérification du mot de passe
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.getEmail(),
                            request.getPassword()
                    )
            );
        } catch (BadCredentialsException e) {
            handleFailedLogin(user, httpRequest);
            throw e;
        }

        if (user == null) {
            throw new IllegalArgumentException("Utilisateur non trouvé");
        }

        // 3. Succès : on remet le compteur à zéro
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);

        auditService.log(user, "LOGIN", "User", "Connexion réussie", httpRequest);

        return buildResponse(user);
    }

    /** Échange un jeton de renouvellement contre un nouveau couple de jetons. */
    public AuthResponse refresh(String refreshToken, HttpServletRequest httpRequest) {
        RefreshTokenService.Rotated rotated = refreshTokenService.rotate(refreshToken, httpRequest);
        User user = rotated.user();

        // Un compte désactivé ou verrouillé ne peut plus renouveler sa session
        if (!user.isEnabled() || !user.isAccountNonLocked()) {
            refreshTokenService.revoke(rotated.newToken());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session expirée, veuillez vous reconnecter");
        }

        return new AuthResponse(jwtService.generateToken(user), rotated.newToken());
    }

    public void logout(String refreshToken, HttpServletRequest httpRequest) {
        User user = refreshTokenService.revoke(refreshToken);
        if (user != null) {
            auditService.log(user, "LOGOUT", "User", "Déconnexion", httpRequest);
        }
    }

    private AuthResponse buildResponse(User user) {
        String accessToken = jwtService.generateToken(user);
        String refreshToken = refreshTokenService.create(user);
        return new AuthResponse(accessToken, refreshToken);
    }

    private void handleFailedLogin(User user, HttpServletRequest httpRequest) {
        if (user == null) {
            // Email inconnu : on journalise sans révéler à l'appelant que le compte n'existe pas
            auditService.log(null, "LOGIN_FAILED", "User", "Tentative avec un email inconnu", httpRequest);
            return;
        }

        int attempts = user.getFailedLoginAttempts() + 1;

        if (attempts >= MAX_FAILED_ATTEMPTS) {
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(LocalDateTime.now().plusMinutes(LOCK_DURATION_MINUTES));
            userRepository.save(user);

            auditService.log(user, "ACCOUNT_LOCKED", "User",
                    "Compte verrouillé " + LOCK_DURATION_MINUTES + " minutes après "
                            + MAX_FAILED_ATTEMPTS + " échecs de connexion", httpRequest);
            throw new ResponseStatusException(HttpStatus.LOCKED, lockedMessage(user));
        }

        user.setFailedLoginAttempts(attempts);
        userRepository.save(user);

        auditService.log(user, "LOGIN_FAILED", "User",
                "Mot de passe incorrect (échec " + attempts + " sur " + MAX_FAILED_ATTEMPTS + ")", httpRequest);
    }

    private boolean isLocked(User user) {
        return user.getLockedUntil() != null && user.getLockedUntil().isAfter(LocalDateTime.now());
    }

    private String lockedMessage(User user) {
        long minutes = Duration.between(LocalDateTime.now(), user.getLockedUntil()).toMinutes() + 1;
        return "Compte temporairement verrouillé après trop d'échecs de connexion. Réessayez dans "
                + minutes + " minute(s).";
    }
}