package pers.clare.hisql.annotation;

import java.lang.annotation.*;

/**
 * Configures JDBC statements created by HiSQL for a repository method.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface SqlOptions {
    /**
     * JDBC fetch size hint. Zero uses the driver default.
     */
    int fetchSize() default 0;

    /**
     * Maximum rows returned by the data query. Zero uses the driver default.
     */
    int maxRows() default 0;

    /**
     * Overrides the JDBC timeout in seconds when positive, including on pagination count statements.
     */
    int timeoutSeconds() default 0;
}
