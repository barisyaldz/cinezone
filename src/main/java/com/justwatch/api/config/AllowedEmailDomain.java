package com.justwatch.api.config;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

@Documented
@Constraint(validatedBy = AllowedEmailDomainValidator.class)
@Target({ ElementType.FIELD })
@Retention(RetentionPolicy.RUNTIME)
public @interface AllowedEmailDomain {
    String message() default "Sadece Gmail, Hotmail, Outlook, Yahoo ve benzeri yaygın e-posta sağlayıcıları kabul edilmektedir";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
