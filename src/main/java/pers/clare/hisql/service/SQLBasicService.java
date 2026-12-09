package pers.clare.hisql.service;

import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.support.JdbcUtils;
import pers.clare.hisql.exception.HiSqlException;
import pers.clare.hisql.function.*;
import pers.clare.hisql.naming.NamingStrategy;
import pers.clare.hisql.page.Page;
import pers.clare.hisql.page.Pagination;
import pers.clare.hisql.page.PaginationMode;
import pers.clare.hisql.page.Sort;
import pers.clare.hisql.store.SQLRequest;
import pers.clare.hisql.support.CommandTypeParser;
import pers.clare.hisql.support.ResultSetConverter;
import pers.clare.hisql.support.SqlLogContext;
import pers.clare.hisql.support.StatementOptions;
import pers.clare.hisql.util.PreparedStatementUtil;

import javax.sql.DataSource;
import java.sql.*;
import java.util.List;
import java.util.Objects;


public interface SQLBasicService {

    DataSource getDataSource();

    String getXmlRoot();

    PaginationMode getPaginationMode();

    NamingStrategy getNaming();

    ResultSetConverter getResultSetConverter();

    CommandTypeParser getCommandTypeParser();

    default Connection getConnection() {
        return DataSourceUtils.getConnection(getDataSource());
    }

    default void releaseConnection(Connection connection) {
        DataSourceUtils.releaseConnection(connection, getDataSource());
    }

    default void closeAll(String sql, Connection connection, ResultSet resultSet) {
        Statement statement = null;
        try {
            if (resultSet != null) {
                statement = resultSet.getStatement();
            }
        } catch (SQLException exception) {
            throw convertToHiSqlException(sql, exception);
        } finally {
            try {
                JdbcUtils.closeResultSet(resultSet);
            } finally {
                try {
                    JdbcUtils.closeStatement(statement);
                } finally {
                    releaseConnection(connection);
                }
            }
        }
    }

    default HiSqlException convertToHiSqlException(Exception e) {
        return convertToHiSqlException(null, e);
    }

    default HiSqlException convertToHiSqlException(String sql, Exception e) {
        if (e instanceof HiSqlException) {
            return (HiSqlException) e;
        }
        return new HiSqlException(sql, e);
    }

    default String buildSortSQL(Sort sort, String sql) {
        return getPaginationMode().buildSortSQL(sort, sql);
    }

    default String buildPaginationSQL(Pagination pagination, String sql) {
        return getPaginationMode().buildPaginationSQL(pagination, sql);
    }

    default Pagination getPagination(Pagination pagination) {
        return Objects.requireNonNullElse(pagination, Pagination.of(0, 20));
    }

    default Pagination toPagination(Sort sort) {
        Pagination pagination = getPagination(null);
        if (sort != null) {
            pagination.setSorts(sort.getSorts());
        }
        return pagination;
    }

    default <R> R execute(
            String sql
            , PreparedStatementCallback<R> callback
    ) {
        return executePrepared(SQLRequest.of(sql), callback);
    }

    private <R> R executePrepared(SQLRequest request, PreparedStatementCallback<R> callback) {
        String sql = request.getSql();
        StatementOptions options = request.getStatementOptions();
        SqlLogContext.debug(request);
        Connection connection = null;
        try {
            connection = getConnection();
            try (PreparedStatement stmt = connection.prepareStatement(sql);
                 var timeout = applyTimeout(stmt, options.timeoutSeconds())) {
                applyRowOptions(stmt, options);
                return callback.apply(stmt);
            }
        } catch (Exception e) {
            throw convertToHiSqlException(sql, e);
        } finally {
            releaseConnection(connection);
        }
    }

    default <R> R query(
            String sql
            , Object[] parameters
            , ResultSetCallback<R> resultSetCallback
    ) {
        Connection connection = null;
        ResultSet resultSet = null;
        try {
            connection = getConnection();
            resultSet = query(connection, sql, parameters);
            return resultSetCallback.apply(resultSet);
        } catch (Exception e) {
            throw convertToHiSqlException(sql, e);
        } finally {
            closeAll(sql, connection, resultSet);
        }
    }

    default <T, R> R query(
            String sql
            , Object[] parameters
            , Class<T> clazz
            , ResultSetHandler<T, R> resultSetHandler
    ) throws HiSqlException {
        return query(sql, parameters, resultSet -> resultSetHandler.apply(getResultSetConverter(), resultSet, clazz));
    }

    default <R> R query(SQLRequest request, ResultSetCallback<R> callback) {
        String sql = request.getSql();
        Object[] parameters = request.getParameters();
        if (!request.hasMetadata()) return query(sql, parameters, callback);

        StatementOptions options = request.getStatementOptions();
        SqlLogContext.debug(request);
        Connection connection = null;
        try {
            connection = getConnection();
            try (Statement statement = createStatement(connection, sql, parameters);
                 var timeout = applyTimeout(statement, options.timeoutSeconds())) {
                applyRowOptions(statement, options);
                try (ResultSet resultSet = executeQuery(statement, sql, parameters)) {
                    return callback.apply(resultSet);
                }
            }
        } catch (Exception e) {
            throw convertToHiSqlException(sql, e);
        } finally {
            releaseConnection(connection);
        }
    }

    default <T, R> R query(SQLRequest request, Class<T> type, ResultSetHandler<T, R> handler) {
        if (!request.hasMetadata()) return query(request.getSql(), request.getParameters(), type, handler);
        return query(request, resultSet -> handler.apply(getResultSetConverter(), resultSet, type));
    }

    private static void applyRowOptions(Statement statement, StatementOptions options) throws SQLException {
        if (options.maxRows() > 0) statement.setMaxRows(options.maxRows());
        if (options.fetchSize() > 0) {
            int fetchSize = options.maxRows() == 0 ? options.fetchSize() : Math.min(options.fetchSize(), options.maxRows());
            statement.setFetchSize(fetchSize);
        }
    }

    private static QueryTimeout applyTimeout(Statement statement, int seconds) throws SQLException {
        if (seconds == 0) return null;
        int previous = statement.getQueryTimeout();
        if (previous == seconds) return null;
        statement.setQueryTimeout(seconds);
        // Some drivers apply this setting to the whole connection.
        return () -> statement.setQueryTimeout(previous);
    }

    default ResultSet query(Connection connection, String sql, Object[] parameters) throws SQLException {
        SqlLogContext.debug(sql);
        Statement statement = createStatement(connection, sql, parameters);
        try {
            return executeQuery(statement, sql, parameters);
        } catch (SQLException | RuntimeException | Error e) {
            JdbcUtils.closeStatement(statement);
            throw e;
        }
    }

    private static Statement createStatement(Connection connection, String sql, Object[] parameters) throws SQLException {
        return parameters == null || parameters.length == 0
                ? connection.createStatement() : connection.prepareStatement(sql);
    }

    private static ResultSet executeQuery(Statement statement, String sql, Object[] parameters) throws SQLException {
        if (statement instanceof PreparedStatement prepared) {
            PreparedStatementUtil.setValue(prepared, parameters);
            return prepared.executeQuery();
        }
        return statement.executeQuery(sql);
    }

    default <T> T insert(
            Class<T> keyType
            , String sql
            , Object... parameters
    ) {
        return executeInsert(keyType, SQLRequest.of(sql, parameters));
    }

    default <T> T insert(SQLRequest request, Class<T> keyType) {
        if (!request.hasMetadata()) return insert(keyType, request.getSql(), request.getParameters());
        return executeInsert(keyType, request);
    }

    private <T> T executeInsert(Class<T> keyType, SQLRequest request) {
        String sql = request.getSql();
        Object[] parameters = request.getParameters();
        SqlLogContext.debug(request);
        if (keyType == null) throw new HiSqlException("GeneratedKey type can not null!");
        Connection connection = null;
        try {
            connection = getConnection();
            boolean parameterized = parameters != null && parameters.length > 0;
            try (Statement statement = parameterized
                    ? connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS) : connection.createStatement();
                 var timeout = applyTimeout(statement, request.getStatementOptions().timeoutSeconds())) {
                if (parameterized) {
                    PreparedStatement prepared = (PreparedStatement) statement;
                    PreparedStatementUtil.setValue(prepared, parameters);
                    prepared.executeUpdate();
                } else {
                    statement.executeUpdate(sql, Statement.RETURN_GENERATED_KEYS);
                }
                if (keyType == void.class || statement.getUpdateCount() == 0) return null;
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    return keys.next() ? keys.getObject(1, keyType) : null;
                }
            }
        } catch (Exception e) {
            throw convertToHiSqlException(sql, e);
        } finally {
            releaseConnection(connection);
        }
    }

    default int update(
            String sql
            , Object... parameters
    ) {
        return toUpdateCount(updateLarge(sql, parameters));
    }

    default int update(SQLRequest request) {
        if (!request.hasMetadata()) return update(request.getSql(), request.getParameters());
        return toUpdateCount(updateLarge(request));
    }

    private static int toUpdateCount(long longValue) {
        return longValue > Integer.MAX_VALUE ? Integer.MAX_VALUE : Integer.MIN_VALUE > longValue ? Integer.MIN_VALUE : (int) longValue;
    }

    default long updateLarge(
            String sql
            , Object... parameters
    ) {
        return executeUpdate(SQLRequest.of(sql, parameters));
    }

    default long updateLarge(SQLRequest request) {
        if (!request.hasMetadata()) return updateLarge(request.getSql(), request.getParameters());
        return executeUpdate(request);
    }

    private long executeUpdate(SQLRequest request) {
        String sql = request.getSql();
        Object[] parameters = request.getParameters();
        SqlLogContext.debug(request);
        Connection connection = null;
        try {
            connection = getConnection();
            try (Statement statement = createStatement(connection, sql, parameters);
                 var timeout = applyTimeout(statement, request.getStatementOptions().timeoutSeconds())) {
                if (statement instanceof PreparedStatement prepared) {
                    PreparedStatementUtil.setValue(prepared, parameters);
                    prepared.executeUpdate();
                } else {
                    statement.executeUpdate(sql);
                }
                return statement.getLargeUpdateCount();
            }
        } catch (Exception e) {
            throw convertToHiSqlException(sql, e);
        } finally {
            releaseConnection(connection);
        }
    }

    default <R> R connection(
            ConnectionOnlyCallback<R> callback
    ) {
        Connection connection = null;
        try {
            connection = getConnection();
            return callback.apply(connection);
        } catch (Exception e) {
            throw convertToHiSqlException(e);
        } finally {
            releaseConnection(connection);
        }
    }

    default <R> R connection(
            String sql
            , Object[] parameters
            , ConnectionCallback<R> callback
    ) {
        Connection connection = null;
        try {
            connection = getConnection();
            return callback.apply(connection, sql, parameters);
        } catch (Exception e) {
            throw new HiSqlException(sql, e);
        } finally {
            releaseConnection(connection);
        }
    }

    default <T, R> R connection(
            Class<T> keyType
            , String sql
            , Object[] parameters
            , ConnectionKeyTypeCallback<T, R> callback
    ) {
        Connection connection = null;
        try {
            connection = getConnection();
            return callback.apply(connection, keyType, sql, parameters);
        } catch (Exception e) {
            throw new HiSqlException(sql, e);
        } finally {
            releaseConnection(connection);
        }
    }

    default <R> R connection(SQLRequest request, ConnectionCallback<R> callback) {
        return connection(request.getSql(), request.getParameters(), callback);
    }

    default <R> R prepared(
            String sql
            , PreparedStatementCallback<R> callback
    ) {
        return execute(sql, callback);
    }

    default <R> R prepared(SQLRequest request, PreparedStatementCallback<R> callback) {
        if (!request.hasMetadata()) return prepared(request.getSql(), callback);
        return executePrepared(request, callback);
    }

    <T> Page<T> toPage(
            Pagination pagination
            , List<T> list
            , String sql
            , Object[] parameters
    );

    default <T> Page<T> toPage(Pagination pagination, List<T> list, SQLRequest request) {
        return toPage(pagination, list, request.getSql(), request.getParameters());
    }

}

@FunctionalInterface
interface QueryTimeout extends AutoCloseable {
    @Override
    void close() throws SQLException;
}
