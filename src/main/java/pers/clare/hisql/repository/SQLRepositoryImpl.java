package pers.clare.hisql.repository;

import pers.clare.hisql.function.ConnectionCallback;
import pers.clare.hisql.function.PreparedStatementCallback;
import pers.clare.hisql.function.ResultSetCallback;
import pers.clare.hisql.service.SQLService;
import pers.clare.hisql.store.SQLRequest;

@SuppressWarnings("unused")
public class SQLRepositoryImpl<S extends SQLService> implements SQLRepository {
    protected final S sqlService;
    protected final Class<?> caller;

    public SQLRepositoryImpl(S sqlService) {
        this(sqlService, null);
    }

    public SQLRepositoryImpl(S sqlService, Class<?> caller) {
        this.sqlService = sqlService;
        this.caller = caller;
    }

    protected SQLRequest request(String sql, Object... parameters) {
        return SQLRequest.of(sql, parameters).withCaller(caller);
    }

    @Override
    public <R> R connection(String sql, Object[] parameters, ConnectionCallback<R> callback) {
        return sqlService.connection(request(sql, parameters), callback);
    }

    @Override
    public <R> R prepared(String sql, PreparedStatementCallback<R> callback) {
        return sqlService.prepared(request(sql), callback);
    }

    @Override
    public <R> R resultSet(String sql, Object[] parameters, ResultSetCallback<R> resultSetCallback) {
        return sqlService.query(request(sql, parameters), resultSetCallback);
    }

    @Override
    public <T> T executeInsert(Class<T> keyType, String sql, Object... args) {
        return sqlService.insert(request(sql, args), keyType);
    }

    @Override
    public int executeUpdate(String sql, Object... args) {
        return sqlService.update(request(sql, args));
    }
}
