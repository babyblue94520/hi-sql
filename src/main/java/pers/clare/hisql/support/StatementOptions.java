package pers.clare.hisql.support;

/**
 * JDBC statement settings. Zero leaves a setting at its default.
 */
public record StatementOptions(int fetchSize, int maxRows, int timeoutSeconds) {
    public static final StatementOptions DEFAULT = new StatementOptions(0, 0, 0);

    public StatementOptions {
        if (fetchSize < 0 || maxRows < 0 || timeoutSeconds < 0) {
            throw new IllegalArgumentException("Statement options must be nonnegative");
        }
    }

    public StatementOptions forCount() {
        if (fetchSize == 0 && maxRows == 0) return this;
        return new StatementOptions(0, 0, timeoutSeconds);
    }
}
