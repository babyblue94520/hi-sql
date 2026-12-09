package pers.clare.hisql.service;

import pers.clare.hisql.exception.HiSqlException;
import pers.clare.hisql.function.ResultSetCallback;
import pers.clare.hisql.function.StoreResultSetHandler;
import pers.clare.hisql.page.Page;
import pers.clare.hisql.page.Pagination;
import pers.clare.hisql.page.Sort;
import pers.clare.hisql.store.SQLCrudStore;
import pers.clare.hisql.store.SQLRequest;
import pers.clare.hisql.store.SQLStore;
import pers.clare.hisql.store.SQLStoreColumn;
import pers.clare.hisql.util.ResultSetUtil;
import pers.clare.hisql.util.SQLQueryUtil;
import pers.clare.hisql.util.SQLStoreFactory;
import pers.clare.hisql.util.SQLStoreSqlUtil;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;

public interface SQLStoreService extends SQLBasicService {

    default <T> SQLCrudStore<T> toStore(T entity) {
        return SQLStoreFactory.buildCrud(this, (Class<T>) entity.getClass());
    }

    default <T> T insert(
            SQLCrudStore<T> store
            , T entity
    ) {
        return insert(store, entity, null);
    }

    default <T> T insert(SQLCrudStore<T> store, T entity, Class<?> caller) {
        if (entity == null) {
            return null;
        }
        try {
            SQLRequest data = SQLStoreSqlUtil.toInsertRequest(store, entity).withCaller(caller);
            SQLStoreColumn autoKey = store.getAutoKey();
            if (autoKey == null) {
                update(data);
            } else {
                autoKey.setValue(entity, insert(data, autoKey.getType()));
            }
            return entity;
        } catch (Exception e) {
            throw new HiSqlException(e);
        }
    }

    default <T> T[] insertAll(
            SQLCrudStore<T> store
            , T[] entities
    ) {
        insertAll(store, Arrays.asList(entities));
        return entities;
    }

    default <T> T[] insertAll(SQLCrudStore<T> store, T[] entities, Class<?> caller) {
        insertAll(store, Arrays.asList(entities), caller);
        return entities;
    }

    default <T> Collection<T> insertAll(
            SQLCrudStore<T> store
            , Collection<T> entities
    ) {
        return insertAll(store, entities, null);
    }

    default <T> Collection<T> insertAll(SQLCrudStore<T> store, Collection<T> entities, Class<?> caller) {
        if (entities == null || entities.isEmpty()) return entities;
        for (T entity : entities) {
            if (caller == null) insert(store, entity);
            else insert(store, entity, caller);
        }
        return entities;
    }

    default <T> int update(
            SQLCrudStore<T> store
            , T entity
    ) {
        return update(store, entity, null);
    }

    default <T> int update(SQLCrudStore<T> store, T entity, Class<?> caller) {
        if (entity == null) {
            return 0;
        }
        try {
            return update(SQLStoreSqlUtil.toUpdateRequest(store, entity).withCaller(caller));
        } catch (Exception e) {
            throw convertToHiSqlException(e);
        }
    }

    default <T> int[] updateAll(
            SQLCrudStore<T> sqlStore
            , T[] entities
    ) {
        return updateAll(sqlStore, Arrays.asList(entities));
    }

    default <T> int[] updateAll(SQLCrudStore<T> store, T[] entities, Class<?> caller) {
        return updateAll(store, Arrays.asList(entities), caller);
    }

    default <T> int[] updateAll(
            SQLCrudStore<T> store
            , Collection<T> entities
    ) {
        return updateAll(store, entities, null);
    }

    default <T> int[] updateAll(SQLCrudStore<T> store, Collection<T> entities, Class<?> caller) {
        if (entities == null || entities.isEmpty()) return new int[0];
        int[] counts = new int[entities.size()];
        int i = 0;
        for (T entity : entities) {
            counts[i++] = caller == null ? update(store, entity) : update(store, entity, caller);
        }
        return counts;
    }

    default <T> int delete(
            SQLCrudStore<T> store
            , T entity
    ) {
        return delete(store, entity, null);
    }

    default <T> int delete(SQLCrudStore<T> store, T entity, Class<?> caller) {
        if (entity == null) {
            return 0;
        }
        String sql = SQLQueryUtil.setValue(store.getDeleteById(), store.getKeyColumns(), entity);
        return update(SQLRequest.of(sql).withCaller(caller));
    }

    default <T> int[] deleteAll(
            SQLCrudStore<T> sqlStore
            , T[] entities
    ) {
        if (entities == null || entities.length == 0) return new int[0];
        return deleteAll(sqlStore, Arrays.asList(entities));
    }

    default <T> int[] deleteAll(SQLCrudStore<T> store, T[] entities, Class<?> caller) {
        if (entities == null || entities.length == 0) return new int[0];
        return deleteAll(store, Arrays.asList(entities), caller);
    }

    default <T> int[] deleteAll(
            SQLCrudStore<T> store
            , Collection<T> entities
    ) {
        return deleteAll(store, entities, null);
    }

    default <T> int[] deleteAll(SQLCrudStore<T> store, Collection<T> entities, Class<?> caller) {
        if (entities == null || entities.isEmpty()) return new int[0];
        int[] counts = new int[entities.size()];
        int i = 0;
        for (T entity : entities) {
            counts[i++] = caller == null ? delete(store, entity) : delete(store, entity, caller);
        }
        return counts;
    }

    default <T> T findByObject(
            T entity
    ) {
        return findByObject(entity, null);
    }

    default <T> T findByObject(T entity, Class<?> caller) {
        if (entity == null) {
            return null;
        }
        return caller == null ? find(toStore(entity), entity) : find(toStore(entity), entity, caller);
    }

    default <T> T insertByObject(
            T entity
    ) {
        return insertByObject(entity, null);
    }

    default <T> T insertByObject(T entity, Class<?> caller) {
        if (entity == null) {
            return null;
        }
        return caller == null ? insert(toStore(entity), entity) : insert(toStore(entity), entity, caller);
    }

    default <T> int updateByObject(
            T entity
    ) {
        return updateByObject(entity, null);
    }

    default <T> int updateByObject(T entity, Class<?> caller) {
        if (entity == null) {
            return 0;
        }
        if (entity instanceof String sql) {
            return update(SQLRequest.of(sql).withCaller(caller));
        } else {
            return caller == null ? update(toStore(entity), entity) : update(toStore(entity), entity, caller);
        }
    }

    default <T> int deleteByObject(
            T entity
    ) {
        return deleteByObject(entity, null);
    }

    default <T> int deleteByObject(T entity, Class<?> caller) {
        if (entity == null) {
            return 0;
        }
        return caller == null ? delete(toStore(entity), entity) : delete(toStore(entity), entity, caller);
    }


    private <T, R> R queryHandler(
            SQLStore<T> sqlStore
            , String sql
            , Sort sort
            , Object[] parameters
            , StoreResultSetHandler<T, R> storeResultSetHandler
    ) {
        return query(buildSortSQL(sort, sql), parameters, sqlStore, storeResultSetHandler);
    }

    default <T, R> R query(
            String sql
            , Object[] parameters
            , SQLStore<T> sqlStore
            , StoreResultSetHandler<T, R> function
    ) throws HiSqlException {
        return query(sql, parameters, mapStoreResult(sql, sqlStore, function));
    }

    default <T, R> R query(SQLRequest request, SQLStore<T> store, StoreResultSetHandler<T, R> handler) {
        if (!request.hasMetadata()) return query(request.getSql(), request.getParameters(), store, handler);
        return query(request, mapStoreResult(request.getSql(), store, handler));
    }

    private <T, R> ResultSetCallback<R> mapStoreResult(String sql, SQLStore<T> store, StoreResultSetHandler<T, R> handler) {
        return resultSet -> {
            try {
                return handler.apply(store, resultSet);
            } catch (Exception e) {
                throw convertToHiSqlException(sql, e);
            }
        };
    }

    default <T> T find(SQLRequest request, SQLStore<T> store) {
        if (!request.hasMetadata()) return find(store, request.getSql(), request.getParameters());
        return find(request, store, null);
    }

    default <T> T find(SQLRequest request, SQLStore<T> store, Sort sort) {
        if (!request.hasMetadata()) return find(store, request.getSql(), sort, request.getParameters());
        return query(request.withSql(buildSortSQL(sort, request.getSql())), store, ResultSetUtil::toInstance);
    }

    default <T> Set<T> findSet(SQLRequest request, SQLStore<T> store, Sort sort) {
        if (!request.hasMetadata()) return findSet(store, request.getSql(), sort, request.getParameters());
        return query(request.withSql(buildSortSQL(sort, request.getSql())), store, ResultSetUtil::toSetInstance);
    }

    default <T> List<T> findAll(SQLRequest request, SQLStore<T> store) {
        if (!request.hasMetadata()) return findAll(store, request.getSql(), request.getParameters());
        return findAll(request, store, null);
    }

    default <T> List<T> findAll(SQLRequest request, SQLStore<T> store, Sort sort) {
        if (!request.hasMetadata()) return findAll(store, request.getSql(), sort, request.getParameters());
        return query(request.withSql(buildSortSQL(sort, request.getSql())), store, ResultSetUtil::toInstances);
    }

    default <T> Page<T> page(SQLRequest request, SQLStore<T> store, Pagination pagination) {
        if (!request.hasMetadata()) return page(store, request.getSql(), pagination, request.getParameters());
        return doPage(store, request, pagination);
    }

    default <T> T find(
            SQLCrudStore<T> sqlStore
            , T entity
    ) {
        return find(sqlStore, entity, null);
    }

    default <T> T find(SQLCrudStore<T> sqlStore, T entity, Class<?> caller) {
        String sql = SQLQueryUtil.setValue(sqlStore.getSelectById(), sqlStore.getKeyColumns(), entity);
        if (caller == null) return queryHandler(sqlStore, sql, null, null, ResultSetUtil::toInstance);
        return find(SQLRequest.of(sql).withCaller(caller), sqlStore);
    }

    default <T> T find(
            SQLStore<T> sqlStore
            , String sql
            , Object... parameters
    ) {
        return queryHandler(sqlStore, sql, null, parameters, ResultSetUtil::toInstance);
    }

    default <T> T find(
            SQLStore<T> sqlStore
            , String sql
            , Sort sort
            , Object... parameters
    ) {
        return queryHandler(sqlStore, sql, sort, parameters, ResultSetUtil::toInstance);
    }

    default <T> Set<T> findSet(
            SQLStore<T> sqlStore
            , String sql
            , Object... parameters
    ) {
        return queryHandler(sqlStore, sql, null, parameters, ResultSetUtil::toSetInstance);
    }

    default <T> Set<T> findSet(
            SQLStore<T> sqlStore
            , String sql
            , Sort sort
            , Object... parameters
    ) {
        return queryHandler(sqlStore, sql, sort, parameters, ResultSetUtil::toSetInstance);
    }

    default <T> List<T> findAll(
            SQLStore<T> sqlStore
            , String sql
            , Object... parameters
    ) {
        return queryHandler(sqlStore, sql, null, parameters, ResultSetUtil::toInstances);
    }

    default <T> List<T> findAll(
            SQLStore<T> sqlStore
            , String sql
            , Sort sort
            , Object... parameters
    ) {
        return queryHandler(sqlStore, sql, sort, parameters, ResultSetUtil::toInstances);
    }


    default <T> Page<T> page(
            SQLStore<T> sqlStore
            , String sql
            , Pagination pagination
            , Object... parameters
    ) {
        return doPage(sqlStore, sql, pagination, parameters);
    }

    default <T> Page<T> page(
            SQLStore<T> sqlStore
            , String sql
            , Sort sort
            , Object... parameters
    ) {
        return doPage(sqlStore, sql, toPagination(sort), parameters);
    }

    default <T> Page<T> page(
            SQLCrudStore<T> sqlStore
            , Pagination pagination
            , Object... parameters
    ) {
        return doPage(sqlStore, sqlStore.getSelect(), pagination, parameters);
    }

    default <T> Page<T> doPage(
            SQLStore<T> sqlStore
            , String sql
            , Pagination pagination
            , Object... parameters
    ) {
        return doPage(sqlStore, SQLRequest.of(sql, parameters), pagination);
    }

    private <T> Page<T> doPage(SQLStore<T> store, SQLRequest request, Pagination pagination) {
        pagination = getPagination(pagination);
        if (pagination.getSize() == 0) return Page.empty(pagination);
        String executeSql = buildPaginationSQL(pagination, request.getSql());
        List<T> records = query(request.withSql(executeSql), store, ResultSetUtil::toInstances);
        return request.hasMetadata()
                ? toPage(pagination, records, request)
                : toPage(pagination, records, request.getSql(), request.getParameters());
    }
}
