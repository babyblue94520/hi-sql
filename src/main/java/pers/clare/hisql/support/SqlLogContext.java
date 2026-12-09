package pers.clare.hisql.support;

import lombok.experimental.UtilityClass;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import pers.clare.hisql.store.SQLRequest;

@UtilityClass
public class SqlLogContext {

    public static void debug(String sql) {
        debug(sql, null, null);
    }

    public static void debug(SQLRequest request) {
        debug(request.getSql(), request.getCaller(), request.getRepositoryMethod());
    }

    private static void debug(String sql, Class<?> caller, RepositoryMethod repositoryMethod) {
        Class<?> loggerClass = caller == null ? SqlLogContext.class : caller;
        Logger log = LogManager.getLogger(loggerClass.getName());
        if (log.isDebugEnabled()) {
            if (repositoryMethod == null) log.debug(sql);
            else log.debug("[{}] {}", repositoryMethod, sql);
        }
    }
}
