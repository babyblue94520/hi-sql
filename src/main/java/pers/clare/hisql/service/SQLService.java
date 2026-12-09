package pers.clare.hisql.service;

import pers.clare.hisql.page.Page;
import pers.clare.hisql.page.Pagination;
import pers.clare.hisql.page.PaginationMode;
import pers.clare.hisql.store.SQLRequest;
import pers.clare.hisql.support.StatementOptions;

import java.util.List;

public interface SQLService extends SQLStoreService, SQLTypeService {

    default <T> Page<T> toPage(
            Pagination pagination
            , List<T> list
            , String sql
            , Object[] parameters
    ) {
        return toPage(pagination, list, SQLRequest.of(sql, parameters));
    }

    @Override
    default <T> Page<T> toPage(Pagination pagination, List<T> list, SQLRequest request) {
        pagination = getPagination(pagination);
        int size = pagination.getSize();
        int page = pagination.getPage();
        long total = getTotal(pagination, list, request);

        return Page.of(page, size, list, total);
    }

    private <T> long getTotal(
            Pagination pagination
            , List<T> list
            , SQLRequest request
    ) {
        int size = pagination.getSize();
        int page = pagination.getPage();
        int listSize = list.size();

        if (listSize == 0 && page == 0) return 0;
        long currentTotal = (long) page * size + listSize;
        StatementOptions options = request.getStatementOptions();
        boolean cappedByMaxRows = options.maxRows() > 0 && listSize == options.maxRows();
        if (listSize > 0 && listSize < size && !cappedByMaxRows) return currentTotal;

        long total = pagination.getTotal();
        if (pagination.isVirtualTotal()) {
            if (total == 0) {
                total = executeCount(request.withOptions(options.forCount()), true);
            }
            if (total < currentTotal || (total == currentTotal && (listSize == size || cappedByMaxRows))) {
                total = currentTotal + size;
            } else if (listSize == 0) {
                total = currentTotal;
            }
        } else if (total == 0 || (total < currentTotal && listSize != 0)) {
            total = executeCount(request.withOptions(options.forCount()), false);
        }
        return total;
    }

    private long executeCount(SQLRequest request, boolean virtual) {
        PaginationMode mode = getPaginationMode();
        // Keep custom count SQL when the request only supplies a logger caller.
        if (request.getCaller() != null && !request.hasOptions() && usesLegacyCount(mode, virtual)) {
            return virtual ? mode.getVirtualTotal(this, request.getSql(), request.getParameters())
                    : mode.getTotal(this, request.getSql(), request.getParameters());
        }
        return virtual ? mode.getVirtualTotal(this, request) : mode.getTotal(this, request);
    }

    private static boolean usesLegacyCount(PaginationMode mode, boolean virtual) {
        String name = virtual ? "getVirtualTotal" : "getTotal";
        try {
            Class<?> type = mode.getClass();
            Class<?> legacyOwner = type.getMethod(name, SQLTypeService.class, String.class, Object[].class).getDeclaringClass();
            Class<?> requestOwner = type.getMethod(name, SQLTypeService.class, SQLRequest.class).getDeclaringClass();
            if (virtual && legacyOwner == PaginationMode.class && requestOwner == PaginationMode.class) {
                return usesLegacyCount(mode, false);
            }
            return requestOwner != legacyOwner && requestOwner.isAssignableFrom(legacyOwner);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }
}
