package org.example.studentservice.util;

import java.util.Optional;
import java.util.UUID;

import org.springframework.http.HttpStatus;

import com.live_class_backend.commons.exception.ErrorCodes;
import com.live_class_backend.commons.exception.ExceptionUtils;
import com.live_class_backend.commons.security.AuthenticatedUser;
import com.live_class_backend.commons.security.CurrentUser;
import com.live_class_backend.commons.security.Roles;

import reactor.core.publisher.Mono;

/** The signed-in student, read from the JWT of the current request. */
public final class CurrentStudent {

    private CurrentStudent() {
    }

    public static Mono<AuthenticatedUser> user() {
        return CurrentUser.get();
    }

    public static Mono<UUID> id() {
        return CurrentUser.get().map(CurrentStudent::idOf);
    }

    /** On public pages: the student's id when a student token was sent, otherwise empty. */
    public static Mono<Optional<UUID>> optionalId() {
        return CurrentUser.get()
                .filter(user -> user.hasRole(Roles.STUDENT))
                .map(user -> Optional.of(idOf(user)))
                .defaultIfEmpty(Optional.empty());
    }

    public static UUID idOf(AuthenticatedUser user) {
        try {
            return UUID.fromString(user.userId());
        }
        catch (IllegalArgumentException ex) {
            throw ExceptionUtils.localizedException(HttpStatus.UNAUTHORIZED, ErrorCodes.UNAUTHORIZED);
        }
    }
}
