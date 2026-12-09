package pers.clare.hisql.page;

import pers.clare.hisql.exception.HiSqlException;
import pers.clare.hisql.service.SQLTypeService;
import pers.clare.hisql.store.SQLRequest;

public interface PaginationMode {


    default String buildSortSQL(
            Sort sort
            , String sql
    ) {
        if (sort == null || sort.getSorts().length == 0) return sql;
        StringBuilder sb = new StringBuilder(sql);
        appendSortSQL(sb, sort.getSorts());
        return sb.toString();
    }

    default String buildPaginationSQL(
            Pagination pagination
            , String sql
    ) {
        if (pagination == null) return sql;
        StringBuilder sb = new StringBuilder(sql);
        appendPaginationSQL(sb, pagination);
        return sb.toString();
    }

    void appendPaginationSQL(StringBuilder sql, Pagination pagination);

    default void appendSortSQL(StringBuilder sql, String[] sorts) {
        if (sorts == null || sorts.length == 0) return;
        sql.append(" ORDER BY ");
        for (String sort : sorts) {
            if (sort == null || sort.isEmpty()) continue;
            if (Character.isUpperCase(sort.charAt(0))) {
                sql.append(sort);
            } else {
                sortTurnCamelCase(sql, sort);
            }
            sql.append(',');
        }
        sql.delete(sql.length() - 1, sql.length());
    }


    default void sortTurnCamelCase(StringBuilder sb, String name) {
        int l = name.length();
        char[] cs = name.toCharArray();
        // 避開開頭空白或者換行
        int start = 0;
        for (char c : cs) {
            if (c != ' ' && c != '\n') break;
            start++;
        }
        char c = cs[start++];
        sb.append(toLowerCase(c));
        boolean turn = true;
        for (int i = start; i < l; i++) {
            c = cs[i];
            if (c == ' ') turn = false; // stop when blank
            if (turn && Character.isUpperCase(c)) {
                c = toLowerCase(c);
                sb.append('_');
            }
            sb.append(c);
        }
    }

    default char toLowerCase(char c) {
        return Character.toLowerCase(check(c));
    }


    default char check(char c) {
        if (c == ';') {
            throw new HiSqlException("Not a legal character ';'");
        }
        return c;
    }

    default long getTotal(
            SQLTypeService service
            , String sql
            , Object[] parameters
    ) {
        String totalSql = "SELECT COUNT(*) FROM(" + sql + ")t";
        return requireTotal(totalSql, service.find(Long.class, totalSql, parameters));
    }

    /**
     * Executes the count using the request options. Override for custom count SQL with statement options.
     */
    default long getTotal(SQLTypeService service, SQLRequest request) {
        if (!request.hasMetadata()) return getTotal(service, request.getSql(), request.getParameters());
        String totalSql = "SELECT COUNT(*) FROM(" + request.getSql() + ")t";
        return requireTotal(totalSql, service.find(request.withSql(totalSql), Long.class));
    }

    private static long requireTotal(String totalSql, Long total) {
        if (total == null) {
            throw new HiSqlException(String.format("Query total error.(%s)", totalSql));
        }

        return total;
    }

    default long getVirtualTotal(
            SQLTypeService service
            , String sql
            , Object[] parameters
    ) {
        return getTotal(service, sql, parameters);
    }

    /**
     * Executes the virtual count using the request options. Override for custom estimates with statement options.
     */
    default long getVirtualTotal(SQLTypeService service, SQLRequest request) {
        if (!request.hasMetadata()) return getVirtualTotal(service, request.getSql(), request.getParameters());
        return getTotal(service, request);
    }
}
