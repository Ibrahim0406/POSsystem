package pl.com.possystem.service;

import pl.com.possystem.entity.User;

public interface AccountLifecycleService {

    void sendEmailVerification(User user);

    void confirmEmail(String token);

    void resendEmailVerification(String email);

    void requestPasswordReset(String email);

    void resetPassword(String token, String newPassword);
}
