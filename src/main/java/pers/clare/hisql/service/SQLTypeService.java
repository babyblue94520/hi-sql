package pers.clare.hisql.service;

import pers.clare.hisql.function.ResultSetHandler;
import pers.clare.hisql.page.Page;
import pers.clare.hisql.page.Pagination;
import pers.clare.hisql.page.Sort;
import pers.clare.hisql.store.SQLRequest;
import pers.clare.hisql.util.ResultSetUtil;

import java.util.List;
import java.util.Map;
import java.util.Set;

public interface SQLTypeService extends SQLBasicService {

    default <T> T find(SQLRequest request, Class<T> returnType) {
        if (!request.hasMetadata()) return find(returnType, request.getSql(), request.getParameters());
        return query(request, returnType, ResultSetUtil::to);
    }

    default <T> List<T> findAll(SQLRequest request, Class<T> returnType) {
        if (!request.hasMetadata()) return findAll(returnType, request.getSql(), request.getParameters());
        return query(request, returnType, ResultSetUtil::toList);
    }

    default <T> Page<T> page(SQLRequest request, Class<T> returnType, Pagination pagination) {
        if (!request.hasMetadata()) return page(returnType, request.getSql(), pagination, request.getParameters());
        return doPage(returnType, request, pagination, ResultSetUtil::toList);
    }

    default <T> Page<Map<String, T>> pageMap(SQLRequest request, Class<T> returnType, Pagination pagination) {
        if (!request.hasMetadata()) return pageMap(returnType, request.getSql(), pagination, request.getParameters());
        return doPage(returnType, request, pagination, ResultSetUtil::toMapList);
    }

    default <T> Map<String, T> findMap(SQLRequest request, Class<T> returnType, Sort sort) {
        if (!request.hasMetadata()) return findMap(returnType, request.getSql(), sort, request.getParameters());
        return query(request.withSql(buildSortSQL(sort, request.getSql())), returnType, ResultSetUtil::toMap);
    }

    default <T> Set<T> findSet(SQLRequest request, Class<T> returnType, Sort sort) {
        if (!request.hasMetadata()) return findSet(returnType, request.getSql(), sort, request.getParameters());
        return query(request.withSql(buildSortSQL(sort, request.getSql())), returnType, ResultSetUtil::toSet);
    }

    default <T> T find(SQLRequest request, Class<T> returnType, Sort sort) {
        if (!request.hasMetadata()) return find(returnType, request.getSql(), sort, request.getParameters());
        return query(request.withSql(buildSortSQL(sort, request.getSql())), returnType, ResultSetUtil::to);
    }

    default <T> Set<Map<String, T>> findAllMapSet(SQLRequest request, Class<T> returnType, Sort sort) {
        if (!request.hasMetadata()) return findAllMapSet(returnType, request.getSql(), sort, request.getParameters());
        return query(request.withSql(buildSortSQL(sort, request.getSql())), returnType, ResultSetUtil::toMapSet);
    }

    default <T> List<Map<String, T>> findAllMap(SQLRequest request, Class<T> returnType, Sort sort) {
        if (!request.hasMetadata()) return findAllMap(returnType, request.getSql(), sort, request.getParameters());
        return query(request.withSql(buildSortSQL(sort, request.getSql())), returnType, ResultSetUtil::toMapList);
    }

    default <T> List<T> findAll(SQLRequest request, Class<T> returnType, Sort sort) {
        if (!request.hasMetadata()) return findAll(returnType, request.getSql(), sort, request.getParameters());
        return query(request.withSql(buildSortSQL(sort, request.getSql())), returnType, ResultSetUtil::toList);
    }

    default <T> Map<String, T> findMap(
            Class<T> returnType
            , String sql
            , Object... parameters
    ) {
        return query(sql, parameters, returnType, ResultSetUtil::toMap);
    }

    default <T> Set<T> findSet(
            Class<T> returnType
            , String sql
            , Object... parameters
    ) {
        return query(sql, parameters, returnType, ResultSetUtil::toSet);
    }

    default <T> T find(
            Class<T> returnType
            , String sql
            , Object... parameters
    ) {
        return query(sql, parameters, returnType, ResultSetUtil::to);
    }

    default <T> Set<Map<String, T>> findAllMapSet(
            Class<T> returnType
            , String sql
            , Object... parameters
    ) {
        return query(sql, parameters, returnType, ResultSetUtil::toMapSet);
    }

    default <T> List<Map<String, T>> findAllMap(
            Class<T> returnType
            , String sql
            , Object... parameters
    ) {
        return query(sql, parameters, returnType, ResultSetUtil::toMapList);
    }

    default <T> List<T> findAll(
            Class<T> returnType
            , String sql
            , Object... parameters
    ) {
        return query(sql, parameters, returnType, ResultSetUtil::toList);
    }

    default <T> Map<String, T> findMap(
            Class<T> returnType
            , String sql
            , Sort sort
            , Object... parameters
    ) {
        return query(buildSortSQL(sort, sql), parameters, returnType, ResultSetUtil::toMap);
    }

    default <T> Set<T> findSet(
            Class<T> returnType
            , String sql
            , Sort sort
            , Object... parameters
    ) {
        return query(buildSortSQL(sort, sql), parameters, returnType, ResultSetUtil::toSet);
    }

    default <T> T find(
            Class<T> returnType
            , String sql
            , Sort sort
            , Object... parameters
    ) {
        return query(buildSortSQL(sort, sql), parameters, returnType, ResultSetUtil::to);
    }


    default <T> Set<Map<String, T>> findAllMapSet(
            Class<T> returnType
            , String sql
            , Sort sort
            , Object... parameters
    ) {
        return query(buildSortSQL(sort, sql), parameters, returnType, ResultSetUtil::toMapSet);
    }

    default <T> List<Map<String, T>> findAllMap(
            Class<T> returnType
            , String sql
            , Sort sort
            , Object... parameters
    ) {
        return query(buildSortSQL(sort, sql), parameters, returnType, ResultSetUtil::toMapList);
    }

    default <T> List<T> findAll(
            Class<T> returnType
            , String sql
            , Sort sort
            , Object... parameters
    ) {
        return query(buildSortSQL(sort, sql), parameters, returnType, ResultSetUtil::toList);
    }

    default <T> Page<T> page(
            Class<T> clazz
            , String sql
            , Object... parameters
    ) {
        return doPage(clazz, sql, null, parameters);
    }

    default <T> Page<T> page(
            Class<T> clazz
            , String sql
            , Sort sort
            , Object... parameters
    ) {
        return doPage(clazz, sql, toPagination(sort), parameters);
    }

    default <T> Page<T> page(
            Class<T> clazz
            , String sql
            , Pagination pagination
            , Object... parameters
    ) {
        return doPage(clazz, sql, pagination, parameters);
    }

    private <T> Page<T> doPage(
            Class<T> clazz
            , String sql
            , Pagination pagination
            , Object... parameters
    ) {
        return doPage(clazz, SQLRequest.of(sql, parameters), pagination, ResultSetUtil::toList);
    }


    default <T> Page<Map<String, T>> pageMap(
            Class<T> clazz
            , String sql
            , Object... parameters
    ) {
        return doPageMap(clazz, sql, null, parameters);
    }

    default <T> Page<Map<String, T>> pageMap(
            Class<T> clazz
            , String sql
            , Sort sort
            , Object... parameters
    ) {
        return doPageMap(clazz, sql, toPagination(sort), parameters);
    }

    default <T> Page<Map<String, T>> pageMap(
            Class<T> clazz
            , String sql
            , Pagination pagination
            , Object... parameters
    ) {
        return doPageMap(clazz, sql, pagination, parameters);
    }

    private <T> Page<Map<String, T>> doPageMap(
            Class<T> clazz
            , String sql
            , Pagination pagination
            , Object... parameters
    ) {
        return doPage(clazz, SQLRequest.of(sql, parameters), pagination, ResultSetUtil::toMapList);
    }

    private <T, R> Page<R> doPage(Class<T> type, SQLRequest request, Pagination pagination,
                                  ResultSetHandler<T, List<R>> handler) {
        pagination = getPagination(pagination);
        if (pagination.getSize() == 0) return Page.empty(pagination);
        String executeSql = buildPaginationSQL(pagination, request.getSql());
        List<R> records = query(request.withSql(executeSql), type, handler);
        return request.hasMetadata()
                ? toPage(pagination, records, request)
                : toPage(pagination, records, request.getSql(), request.getParameters());
    }

}
