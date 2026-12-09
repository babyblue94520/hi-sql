package pers.clare.hisql.method;

import lombok.experimental.UtilityClass;
import lombok.extern.log4j.Log4j2;
import org.aopalliance.intercept.MethodInterceptor;
import pers.clare.hisql.annotation.HiSql;
import pers.clare.hisql.annotation.SqlOptions;
import pers.clare.hisql.constant.CommandType;
import pers.clare.hisql.exception.HiSqlException;
import pers.clare.hisql.function.ArgumentHandler;
import pers.clare.hisql.function.ConnectionCallback;
import pers.clare.hisql.function.PreparedStatementCallback;
import pers.clare.hisql.function.ResultSetCallback;
import pers.clare.hisql.page.Page;
import pers.clare.hisql.page.Pagination;
import pers.clare.hisql.page.Sort;
import pers.clare.hisql.query.SQLQueryBuilder;
import pers.clare.hisql.query.SQLQueryReplaceBuilder;
import pers.clare.hisql.repository.SQLCrudRepository;
import pers.clare.hisql.repository.SQLRepository;
import pers.clare.hisql.service.SQLService;
import pers.clare.hisql.store.SQLRequest;
import pers.clare.hisql.store.SQLStore;
import pers.clare.hisql.support.RepositoryMethod;
import pers.clare.hisql.support.SqlReplacer;
import pers.clare.hisql.support.StatementOptions;
import pers.clare.hisql.util.*;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Type;
import java.util.*;
import java.util.function.Function;

@Log4j2
@UtilityClass
public class SQLMethodFactory {

    public static Map<Method, MethodInterceptor> create(
            Class<?> repositoryInterface
            , SQLService service
    ) {
        Map<Method, MethodInterceptor> methodInterceptors = new HashMap<>();
        buildSqlInvoke(repositoryInterface, repositoryInterface, service, methodInterceptors);
        return methodInterceptors;
    }

    private static void buildSqlInvoke(
            Class<?> clazz
            , Class<?> repositoryInterface
            , SQLService sqlService
            , Map<Method, MethodInterceptor> methodInterceptors
    ) {
        if (clazz == null
            || clazz == SQLRepository.class
            || clazz == SQLCrudRepository.class
        ) return;
        Class<?>[] superInterfaces = clazz.getInterfaces();
        for (Class<?> superInterface : superInterfaces) {
            buildSqlInvoke(superInterface, repositoryInterface, sqlService, methodInterceptors);
        }
        Method[] methods = ClassUtil.getDeclaredMethods(clazz);
        Map<String, String> commandMap = SQLInjector.getContents(sqlService.getXmlRoot(), clazz);
        for (Method method : methods) {
            if (methodInterceptors.containsKey(method)) continue;
            int modifier = method.getModifiers();
            if (Modifier.isStatic(modifier) || !Modifier.isPublic(modifier)) continue;
            RepositoryMethod repositoryMethod = new RepositoryMethod(repositoryInterface, method);
            boolean optional = false;
            Type returnType = method.getGenericReturnType();
            if (method.getReturnType() == Optional.class) {
                optional = true;
                returnType = TypeUtil.getValueType(returnType, 0);
            }

            ArgumentParseUtil.ParseResult parseResult = ArgumentParseUtil.build(method);
            String command = null;
            boolean autoKey = false;
            HiSql hiSql = method.getAnnotation(HiSql.class);
            if (hiSql != null) {
                command = hiSql.value();
                autoKey = hiSql.returnIncrementKey();
            }
            if (command == null || command.isEmpty()) {
                command = commandMap.get(method.getName());
                if (command == null || command.isEmpty()) {
                    throw new HiSqlException("Method must set XML or @HiSql").withRepositoryMethod(repositoryMethod);
                }
            }
            command = SQLStoreSqlUtil.normalizeWhitespace(command);

            // check start with 'from'
            if (command.regionMatches(true, 0, "FROM", 0, 4)) {
                command = SQLStoreSqlUtil.appendSelectColumns(sqlService, returnType, command);
                log.debug("{}.{} append SELECT columns '{}'.", clazz.getSimpleName(), method.getName(), command);
            }

            int commandType = sqlService.getCommandTypeParser().parse(command);

            Function<Object[], String> sqlProcessor = buildSqlProcessor(
                    command
                    , parseResult.getGetters()
                    , parseResult.getSqlReplacers()
            );
            RequestSqlInvoke sqlInvoke = buildInvoke(sqlService, parseResult, returnType, commandType, autoKey);
            if (sqlInvoke == null) {
                throw new HiSqlException("Unsupported return type: %s", returnType).withRepositoryMethod(repositoryMethod);
            }

            SqlOptions annotation = method.getAnnotation(SqlOptions.class);
            StatementOptions options = annotation == null ? StatementOptions.DEFAULT
                    : new StatementOptions(annotation.fetchSize(), annotation.maxRows(), annotation.timeoutSeconds());
            String sqlTemplate = command;
            boolean bindArguments = sqlProcessor == null || parseResult.getConnection() != null || parseResult.getResultSet() != null;
            boolean wrapOptional = optional;
            methodInterceptors.put(method, invocation -> {
                Object[] arguments = invocation.getArguments();
                String sql = sqlProcessor == null ? sqlTemplate : sqlProcessor.apply(arguments);
                SQLRequest request = SQLRequest.forRepository(sql, bindArguments ? arguments : null, options, repositoryMethod);
                Object result = sqlInvoke.apply(sqlService, request, arguments);
                return wrapOptional ? Optional.ofNullable(result) : result;
            });
        }
    }

    private static RequestSqlInvoke buildInvoke(
            SQLService sqlService
            , ArgumentParseUtil.ParseResult parseResult
            , Type returnType
            , int commandType
            , boolean autoKey
    ) {
        RequestSqlInvoke sqlInvoke = null;
        if (parseResult.hasCallback()) {
            sqlInvoke = buildCallbackSqlInvoke(
                    commandType
                    , parseResult.getConnection()
                    , parseResult.getPreparedStatement()
                    , parseResult.getResultSet()
            );
        } else {
            switch (commandType) {
                case CommandType.QUERY:
                    sqlInvoke = buildSqlSelectInvoke(
                            returnType
                            , sqlService
                            , parseResult.getPagination()
                            , parseResult.getSort()
                    );
                    break;
                case CommandType.UPDATE:
                    if (autoKey) {
                        sqlInvoke = buildSqlInsertInvoke(returnType);
                    } else {
                        sqlInvoke = buildSqlUpdateInvoke(returnType);
                    }
                    break;
                default:

            }
        }

        return sqlInvoke;

    }

    private static RequestSqlInvoke buildCallbackSqlInvoke(
            int commandType
            , ArgumentHandler<ConnectionCallback<?>> connectionCallbackGetter
            , ArgumentHandler<PreparedStatementCallback<?>> preparedStatementCallbackGetter
            , ArgumentHandler<ResultSetCallback<?>> resultSetCallbackGetter
    ) {
        if (connectionCallbackGetter != null) {
            return (service, request, arguments) -> service.connection(request, connectionCallbackGetter.apply(arguments));
        }

        if (preparedStatementCallbackGetter != null) {
            return (service, request, arguments) -> service.prepared(request, preparedStatementCallbackGetter.apply(arguments));
        }

        if (resultSetCallbackGetter != null) {
            if (CommandType.QUERY == commandType) {
                return (service, request, arguments) -> service.query(request, resultSetCallbackGetter.apply(arguments));
            }
        }
        return null;
    }


    /**
     * build method interceptor by command type
     */
    private static RequestSqlInvoke buildSqlSelectInvoke(
            Type type
            , SQLService sqlService
            , ArgumentHandler<Pagination> paginationHandler
            , ArgumentHandler<Sort> sortHandler
    ) {
        Class<?> returnClass = TypeUtil.toWrapperClass(type);
        if (Collection.class.isAssignableFrom(returnClass)) {
            if (returnClass == Set.class) {
                return buildSet(type, sqlService, sortHandler);
            } else {
                return buildList(type, sqlService, sortHandler);
            }
        } else if (returnClass.isArray()) {
            return buildList(type, sqlService, sortHandler);
        } else if (returnClass == Map.class) {
            Class<?> valueClass = TypeUtil.getValueClass(TypeUtil.getValueType(type, 0), 1);
            return (service, request, arguments) -> service.findMap(request, valueClass, applySort(sortHandler, arguments));
        } else if (Page.class.isAssignableFrom(returnClass)) {
            return buildPage(type, sqlService, paginationHandler, sortHandler);
        } else {
            if (returnClass.isPrimitive()) {
                final Class<?> objectClass = TypeUtil.toWrapperClass(returnClass);
                return (service, request, arguments) -> {
                    Object result = service.find(request, objectClass, applySort(sortHandler, arguments));
                    return Objects.requireNonNullElse(result, TypeUtil.getDefaultValue(returnClass, result));
                };
            } else if (ClassUtil.isIgnore(returnClass)) {
                final Class<?> objectClass = TypeUtil.toWrapperClass(returnClass);
                return (service, request, arguments) -> service.find(request, objectClass, applySort(sortHandler, arguments));
            } else {
                SQLStore<?> sqlStore = SQLStoreFactory.build(sqlService, returnClass);
                return (service, request, arguments) -> service.find(request, sqlStore, applySort(sortHandler, arguments));
            }
        }
    }

    private static RequestSqlInvoke buildSqlInsertInvoke(
            Type type
    ) {
        Class<?> keyClass = TypeUtil.toWrapperClass(type);
        return (service, request, arguments) -> service.insert(request, keyClass);
    }

    /**
     * build method interceptor by command type
     */
    private static RequestSqlInvoke buildSqlUpdateInvoke(
            Type type
    ) {
        Class<?> returnClass = TypeUtil.toWrapperClass(type);
        if (returnClass == int.class
            || returnClass == Integer.class
            || returnClass == void.class
        ) {
            return (service, request, arguments) -> service.update(request);
        } else if (returnClass == long.class
                   || returnClass == Long.class
        ) {
            return (service, request, arguments) -> service.updateLarge(request);
        } else {
            throw new HiSqlException("Unsupported type : %s", returnClass);
        }
    }

    /**
     * build set result method interceptor
     */
    private static RequestSqlInvoke buildSet(
            Type type
            , SQLService sqlService
            , ArgumentHandler<Sort> sortHandler
    ) {
        Class<?> returnClass = TypeUtil.getValueClass(type, 0);
        if (returnClass == Map.class) {
            Class<?> valueClass = TypeUtil.getValueClass(TypeUtil.getValueType(type, 0), 1);
            return (service, request, arguments) -> service.findAllMapSet(request, valueClass, applySort(sortHandler, arguments));
        } else {
            if (ClassUtil.isIgnore(returnClass)) {
                return (service, request, arguments) -> service.findSet(request, returnClass, applySort(sortHandler, arguments));
            } else {
                SQLStore<?> sqlStore = SQLStoreFactory.build(sqlService, returnClass);
                return (service, request, arguments) -> service.findSet(request, sqlStore, applySort(sortHandler, arguments));
            }
        }
    }

    /**
     * build list result method interceptor
     */
    private static RequestSqlInvoke buildList(
            Type type
            , SQLService sqlService
            , ArgumentHandler<Sort> sortHandler
    ) {
        Class<?> returnClass = TypeUtil.getValueClass(type, 0);
        if (returnClass == Map.class) {
            Class<?> valueClass = TypeUtil.getValueClass(TypeUtil.getValueType(type, 0), 1);
            return (service, request, arguments) -> service.findAllMap(request, valueClass, applySort(sortHandler, arguments));
        } else {
            if (ClassUtil.isIgnore(returnClass)) {
                return (service, request, arguments) -> service.findAll(request, returnClass, applySort(sortHandler, arguments));
            } else {
                SQLStore<?> sqlStore = SQLStoreFactory.build(sqlService, returnClass);
                return (service, request, arguments) -> service.findAll(request, sqlStore, applySort(sortHandler, arguments));
            }
        }
    }

    /**
     * build page result method interceptor
     */
    private static RequestSqlInvoke buildPage(
            Type type
            , SQLService sqlService
            , ArgumentHandler<Pagination> paginationHandler
            , ArgumentHandler<Sort> sortHandler
    ) {
        Class<?> returnClass = TypeUtil.getValueClass(type, 0);
        if (returnClass == Map.class) {
            Class<?> valueClass = TypeUtil.getValueClass(TypeUtil.getValueType(type, 0), 1);
            return (service, request, arguments) ->
                    service.pageMap(request, valueClass, resolvePagination(service, paginationHandler, sortHandler, arguments));
        }
        if (ClassUtil.isIgnore(returnClass)) {
            return (service, request, arguments) ->
                    service.page(request, returnClass, resolvePagination(service, paginationHandler, sortHandler, arguments));
        }
        SQLStore<?> sqlStore = SQLStoreFactory.build(sqlService, returnClass);
        return (service, request, arguments) ->
                service.page(request, sqlStore, resolvePagination(service, paginationHandler, sortHandler, arguments));
    }

    private static Pagination resolvePagination(
            SQLService service
            , ArgumentHandler<Pagination> paginationHandler
            , ArgumentHandler<Sort> sortHandler
            , Object[] arguments
    ) {
        if (paginationHandler != null) return paginationHandler.apply(arguments);
        return service.toPagination(applySort(sortHandler, arguments));
    }

    private static Sort applySort(ArgumentHandler<Sort> handler, Object[] arguments) {
        if (handler == null) return null;
        return handler.apply(arguments);
    }

    private static Function<Object[], String> buildSqlProcessor(
            String command
            , Map<String, ArgumentHandler<?>> handlerMap
            , List<ArgumentHandler<SqlReplacer>> sqlReplacers
    ) {

        char[] cs = command.toCharArray();
        SQLQueryReplaceBuilder sqlQueryReplaceBuilder = SQLQueryReplaceBuilder.create(cs);
        if (sqlQueryReplaceBuilder.hasKey()) {
            return arguments -> SQLQueryUtil.to(sqlQueryReplaceBuilder, arguments, handlerMap, sqlReplacers).toString();
        }
        SQLQueryBuilder sqlQueryBuilder = SQLQueryBuilder.create(cs);
        if (sqlQueryBuilder.hasKey()) {
            return arguments -> SQLQueryUtil.to(sqlQueryBuilder, arguments, handlerMap).toString();
        }
        return null;
    }

    @FunctionalInterface
    private interface RequestSqlInvoke {
        Object apply(SQLService service, SQLRequest request, Object[] arguments);
    }
}
