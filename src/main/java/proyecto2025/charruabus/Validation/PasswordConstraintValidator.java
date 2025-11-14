package proyecto2025.charruabus.Validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class PasswordConstraintValidator
        implements ConstraintValidator<ValidPassword, String> {

    private static final String REGEX =
            "^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z])(?=.*[!@#\\$%\\^&\\*]).{8,}$";

    @Override
    public boolean isValid(String pwd, ConstraintValidatorContext ctx) {
        if (pwd == null) return false;
        return pwd.matches(REGEX);
    }
}
