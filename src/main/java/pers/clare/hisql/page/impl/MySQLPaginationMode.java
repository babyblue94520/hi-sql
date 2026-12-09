package pers.clare.hisql.page.impl;

import pers.clare.hisql.exception.HiSqlException;
import pers.clare.hisql.page.Pagination;
import pers.clare.hisql.page.PaginationMode;
import pers.clare.hisql.service.SQLTypeService;
import pers.clare.hisql.store.SQLRequest;
import pers.clare.hisql.util.ResultSetUtil;

import java.math.BigInteger;
import java.util.Map;

@SuppressWarnings("unused")
public class MySQLPaginationMode implements PaginationMode {
    public void appendPaginationSQL(
            StringBuilder sql
            , Pagination pagination
    ) {
        appendSortSQL(sql, pagination.getSorts());
        int start = pagination.isCursor() ? 0 : pagination.getSize() * pagination.getPage();
        sql.append(" LIMIT ")
                .append(start)
                .append(',')
                .append(pagination.getSize());
    }

    @Override
    public long getVirtualTotal(
            SQLTypeService service
            , String sql
            , Object[] parameters
    ) {
        String virtualTotalSql = "EXPLAIN " + sql;
        return readVirtualTotal(virtualTotalSql, service.findMap(Object.class, virtualTotalSql, parameters));
    }

    @Override
    public long getVirtualTotal(SQLTypeService service, SQLRequest request) {
        if (!request.hasMetadata()) return getVirtualTotal(service, request.getSql(), request.getParameters());
        String virtualTotalSql = "EXPLAIN " + request.getSql();
        return readVirtualTotal(virtualTotalSql, service.query(request.withSql(virtualTotalSql), Object.class, ResultSetUtil::toMap));
    }

    private long readVirtualTotal(String virtualTotalSql, Map<String, Object> result) {
        BigInteger rows = (BigInteger) result.get("rows");
        if (rows == null) {
            throw new HiSqlException(String.format("Query virtual total error.(%s)", virtualTotalSql));
        }
        return rows.longValue();
    }

}
