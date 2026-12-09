package pers.clare.hisql.store;

import lombok.Getter;
import pers.clare.hisql.support.RepositoryMethod;
import pers.clare.hisql.support.StatementOptions;

import java.util.Objects;

@Getter
public class SQLRequest {
    private final String sql;
    private final Object[] parameters;
    private final StatementOptions statementOptions;
    private final Class<?> caller;
    private final RepositoryMethod repositoryMethod;

    public SQLRequest(String sql, Object[] parameters) {
        this(sql, parameters, StatementOptions.DEFAULT);
    }

    public SQLRequest(String sql, Object[] parameters, StatementOptions statementOptions) {
        this(sql, parameters, statementOptions, null);
    }

    public SQLRequest(String sql, Object[] parameters, StatementOptions statementOptions, Class<?> caller) {
        this(sql, parameters, statementOptions, caller, null);
    }

    private SQLRequest(String sql, Object[] parameters, StatementOptions statementOptions,
                       Class<?> caller, RepositoryMethod repositoryMethod) {
        this.sql = sql;
        this.parameters = parameters;
        this.statementOptions = Objects.requireNonNull(statementOptions);
        this.caller = caller;
        this.repositoryMethod = repositoryMethod;
    }

    public static SQLRequest of(String sql, Object... parameters) {
        return new SQLRequest(sql, parameters);
    }

    public static SQLRequest forRepository(String sql, Object[] parameters, StatementOptions options,
                                           RepositoryMethod repositoryMethod) {
        return new SQLRequest(sql, parameters, options, repositoryMethod.repositoryInterface(), repositoryMethod);
    }

    public SQLRequest withOptions(StatementOptions statementOptions) {
        if (this.statementOptions.equals(statementOptions)) return this;
        return new SQLRequest(sql, parameters, statementOptions, caller, repositoryMethod);
    }

    public SQLRequest withSql(String sql) {
        if (Objects.equals(this.sql, sql)) return this;
        return new SQLRequest(sql, parameters, statementOptions, caller, repositoryMethod);
    }

    public SQLRequest withCaller(Class<?> caller) {
        if (this.caller == caller) return this;
        return new SQLRequest(sql, parameters, statementOptions, caller);
    }

    public boolean hasOptions() {
        return !StatementOptions.DEFAULT.equals(statementOptions);
    }

    public boolean hasMetadata() {
        return caller != null || hasOptions();
    }

}
