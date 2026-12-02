package pers.clare.hisql.repository;

import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import pers.clare.hisql.data.entity.User;
import pers.clare.hisql.data.entity.UserSimple;
import pers.clare.hisql.data.repository.CustomRepository;
import pers.clare.hisql.exception.HiSqlException;
import pers.clare.hisql.page.Page;
import pers.clare.hisql.page.Pagination;
import pers.clare.hisql.page.Sort;
import pers.clare.hisql.support.SqlReplace;
import pers.clare.hisql.support.SqlReplacer;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS;

@TestInstance(PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@SpringBootTest
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class SQLRepositoryTest {

    private final CustomRepository customRepository;

    User build() {
        String account = String.valueOf(System.currentTimeMillis());
        Long id = customRepository.insert(account);
        User user = customRepository.findById(id);
        assertNotNull(user);
        return user;
    }

    @BeforeEach
    void before() {
        customRepository.delete();
    }

    @Test
    void insert() {
        long prevId = 0;
        for (int i = 0; i < 5; i++) {
            User user = build();
            assertNotNull(customRepository.findById(user.getId()));
            assertTrue(user.getId() > prevId);
            prevId = user.getId();
        }
    }

    @Test
    void update() {
        User user = build();
        String name = String.valueOf(System.currentTimeMillis());
        customRepository.update(user.getId(), name);
        user = customRepository.findById(user.getId());
        assertEquals(name, user.getName());
    }

    @Test
    void updateByUser() {
        User user = build();
        String name = String.valueOf(System.currentTimeMillis());
        user.setName(name);
        customRepository.update(user);
        user = customRepository.findById(user.getId());
        assertEquals(name, user.getName());
    }

    @Test
    void deleteByUser() {
        User user = build();
        String name = String.valueOf(System.currentTimeMillis());
        user.setName(name);
        customRepository.delete(user);
        user = customRepository.findById(user.getId());
        assertNull(user);
    }

    @Test
    void findByAccount() {
        String account = String.valueOf(System.currentTimeMillis());
        for (int i = 0; i < 5; i++) {
            customRepository.insert(account);
        }

        List<User> users = customRepository.findAllByAccount(account);
        assertEquals(5, users.size());

        users = customRepository.findAllByAccount2(account);
        assertEquals(5, users.size());

        assertNotNull(customRepository.findByAccount(account));
    }

    @Test
    void findSimpleById() {
        User user = build();
        UserSimple userSimple = customRepository.findSimpleById(user.getId());
        assertNotNull(userSimple);
        assertEquals(userSimple.getId(), user.getId());
        assertEquals(userSimple.getAccount(), user.getAccount());
        assertEquals(userSimple.getName(), user.getName());
        assertEquals(userSimple.getEmail(), user.getEmail());
    }

    @Test
    void findMapById() {
        User user = build();
        Map<String, Object> map = customRepository.findMapById(user.getId());
        assertNotNull(map);
        assertEquals(map.get("ID"), user.getId());
        assertEquals(map.get("ACCOUNT"), user.getAccount());
        assertEquals(map.get("NAME"), user.getName());
        assertEquals(map.get("EMAIL"), user.getEmail());
        map = customRepository.findMapById2(user.getId());
        assertNotNull(map);
        assertEquals(map.get("ID"), user.getId());
        assertEquals(map.get("ACCOUNT"), user.getAccount());
        assertEquals(map.get("NAME"), user.getName());
        assertEquals(map.get("EMAIL"), user.getEmail());
    }

    @Test
    void findAllSet() {
        int count = 5;
        String account = String.valueOf(System.currentTimeMillis());
        for (int i = 0; i < count; i++) {
            customRepository.insert(account);
        }
        List<UserSimple> users = customRepository.findAll();
        assertEquals(count, users.size());
        Set<UserSimple> userSet = customRepository.findAllSet();
        assertEquals(1, userSet.size());
    }

    @Test
    void findAllMapSet() {
        int count = 5;
        String account = String.valueOf(System.currentTimeMillis());
        for (int i = 0; i < count; i++) {
            customRepository.insert(account);
        }
        List<UserSimple> users = customRepository.findAll();
        assertEquals(count, users.size());
        Set<Map<String, Object>> userSet = customRepository.findAllMapSet();
        assertEquals(count, userSet.size());
    }

    @Test
    void pageByAccount() {
        Page<User> page = customRepository.pageByAccount("");
        assertNotNull(page);
        assertNotNull(page.getRecords());
        assertEquals(0, page.getTotal());
        customRepository.delete();
        int count = 5;
        String account = String.valueOf(System.currentTimeMillis());
        for (int i = 0; i < count; i++) {
            customRepository.insert(account);
        }
        page = customRepository.pageByAccount(account);
        assertEquals(count, page.getRecords().size());
        assertEquals(count, page.getTotal());
    }

    @Test
    void pageByAccount2() {
        int count = 5;
        String account = String.valueOf(System.currentTimeMillis());
        for (int i = 0; i < count; i++) {
            customRepository.insert(account);
        }
        Pagination pagination = Pagination.of(0, 3);
        Page<User> page = customRepository.pageByAccount(pagination, account);
        assertEquals(pagination.getSize(), page.getRecords().size());
        assertEquals(count, page.getTotal());

        pagination = Pagination.of(1, 3);
        page = customRepository.pageByAccount(pagination, account);
        assertEquals(2, page.getRecords().size());
        assertEquals(count, page.getTotal());

        pagination = Pagination.of(3, 3);
        page = customRepository.pageByAccount(pagination, account);
        assertEquals(0, page.getRecords().size());
        assertEquals(count, page.getTotal());
    }

    @Test
    void total() {
        // Test empty first page inference
        Pagination emptyPagination = Pagination.of(0, 3);
        Page<User> emptyPage = customRepository.pageByAccount(emptyPagination, "non_existent_account");
        assertEquals(0, emptyPage.getTotal());
        assertEquals(0, emptyPage.getRecords().size());

        int count = 5;
        String account = String.valueOf(System.currentTimeMillis());
        for (int i = 0; i < count; i++) {
            customRepository.insert(account);
        }
        Pagination pagination = Pagination.of(0, 3);
        Page<User> page;
        do {
            page = customRepository.pageByAccount(pagination, account);
            assertEquals(count, page.getTotal());
            pagination = pagination.next();
            pagination.setTotal(page.getTotal());
        } while (!page.getRecords().isEmpty());

        for (int i = 0; i < count; i++) {
            customRepository.insert(account);
        }
        page = customRepository.pageByAccount(pagination, account);
        assertEquals(count * 2, page.getTotal());

        // Test over-reported total correction (last page inference)
        Pagination staleLargePagination = Pagination.of(3, 3);
        staleLargePagination.setTotal(100L);
        Page<User> lastPage = customRepository.pageByAccount(staleLargePagination, account);
        assertEquals(1, lastPage.getRecords().size());
        assertEquals(10L, lastPage.getTotal());

        // Test under-reported total correction (triggers db query)
        Pagination staleSmallPagination = Pagination.of(0, 3);
        staleSmallPagination.setTotal(1L);
        Page<User> queriedPage = customRepository.pageByAccount(staleSmallPagination, account);
        assertEquals(10L, queriedPage.getTotal());
    }


    @Test
    void virtualTotal() {
        // Test empty first page inference
        Pagination emptyPagination = Pagination.of(0, 3);
        emptyPagination.setVirtualTotal(true);
        Page<User> emptyPage = customRepository.pageByAccount(emptyPagination, "non_existent_account");
        assertEquals(0, emptyPage.getTotal());
        assertEquals(0, emptyPage.getRecords().size());

        int count = 5;
        String account = String.valueOf(System.currentTimeMillis());
        for (int i = 0; i < count; i++) {
            customRepository.insert(account);
        }
        Pagination pagination = Pagination.of(0, 3);
        pagination.setVirtualTotal(true);
        Page<User> page;
        do {
            page = customRepository.pageByAccount(pagination, account);
            if (Objects.equals(page.getSize(), page.getRecords().size())) {
                assertNotEquals(count, page.getTotal());
            } else {
                assertEquals(count, page.getTotal());
            }
            pagination = pagination.next();
            pagination.setTotal(page.getTotal());
        } while (!page.getRecords().isEmpty());

        for (int i = 0; i < count; i++) {
            customRepository.insert(account);
        }
        page = customRepository.pageByAccount(pagination, account);
        assertEquals(count * 2, page.getTotal());

        // Test over-reported total correction (last page inference)
        Pagination staleLargePagination = Pagination.of(3, 3);
        staleLargePagination.setVirtualTotal(true);
        staleLargePagination.setTotal(100L);
        Page<User> lastPage = customRepository.pageByAccount(staleLargePagination, account);
        assertEquals(1, lastPage.getRecords().size());
        assertEquals(10L, lastPage.getTotal());

        // Test under-reported total correction (virtual mode adds size to currentTotal)
        Pagination staleSmallPagination = Pagination.of(0, 3);
        staleSmallPagination.setVirtualTotal(true);
        staleSmallPagination.setTotal(1L);
        Page<User> correctedVirtualPage = customRepository.pageByAccount(staleSmallPagination, account);
        assertEquals(3, correctedVirtualPage.getRecords().size());
        assertEquals(6L, correctedVirtualPage.getTotal()); // size + currentTotal
    }

    @Test
    void totalPerformanceOnEmptyPage() {
        int count = 5;
        String account = String.valueOf(System.currentTimeMillis());
        for (int i = 0; i < count; i++) {
            customRepository.insert(account);
        }

        // Real total is 5.
        // Request page 10 (offset 30, since size is 3).
        Pagination pagination = Pagination.of(10, 3);
        pagination.setTotal(100L); // Over-reported stale total

        Page<User> page = customRepository.pageByAccount(pagination, account);

        assertEquals(0, page.getRecords().size());
        assertEquals(100L, page.getTotal());

        pagination = Pagination.of(100, 3);
        pagination.setTotal(100L); // Over-reported stale total

        page = customRepository.pageByAccount(pagination, account);

        assertEquals(0, page.getRecords().size());
        assertEquals(100L, page.getTotal());
    }

    @Test
    void virtualTotalFullPageBoundary() {
        int count = 10;
        String account = String.valueOf(System.currentTimeMillis());
        for (int i = 0; i < count; i++) {
            customRepository.insert(account);
        }

        // 模擬：真實只有 10 筆，我們查第 0 頁，size = 10 (剛好查滿)
        Pagination pagination = Pagination.of(0, 10);
        pagination.setVirtualTotal(true);
        pagination.setTotal(10L); // 故意設定 total 剛好等於目前的筆數

        Page<User> page = customRepository.pageByAccount(pagination, account);

        assertEquals(10, page.getRecords().size());
        // 驗證：因為頁面是滿的 (10 == 10)，系統自動加送一個 size = 10，總數變為 20。
        assertEquals(20L, page.getTotal());
    }

    @Test
    void virtualTotalFakeConvergence() {
        int count = 5;
        String account = String.valueOf(System.currentTimeMillis());
        for (int i = 0; i < count; i++) {
            customRepository.insert(account);
        }

        Pagination pagination = Pagination.of(10, 3);
        pagination.setVirtualTotal(true);
        pagination.setTotal(100L);

        Page<User> page = customRepository.pageByAccount(pagination, account);

        assertEquals(0, page.getRecords().size());
        // In virtual mode, we stick to currentTotal (30 in this case) as the capped estimate.
        assertEquals(30L, page.getTotal());
    }


    @Test
    void sort() {
        int count = 5;
        String account = String.valueOf(System.currentTimeMillis());
        for (int i = 0; i < count; i++) {
            customRepository.insert(account);
        }
        List<User> users = customRepository.findAllByAccount(Sort.of("id DESC,account ASC"), account);
        long prevId = Long.MAX_VALUE;
        for (User user : users) {
            assertTrue(prevId > user.getId());
            prevId = user.getId();
        }
        users = customRepository.findAllByAccount(Sort.of("id ASC,account ASC"), account);
        prevId = 0;
        for (User user : users) {
            assertTrue(prevId < user.getId());
            prevId = user.getId();
        }
    }

    @Test
    void whereInArray() {
        int count = 5;
        int total = 0;
        String account = String.valueOf(System.currentTimeMillis());
        for (int i = 0; i < count; i++, total++) {
            customRepository.insert(account);
        }
        Long[] ids = new Long[count];
        for (int i = 0; i < count; i++, total++) {
            ids[i] = customRepository.insert(account);
        }
        assertEquals(total, customRepository.count());
        List<User> users = customRepository.findAll(ids, account);
        assertEquals(count, users.size());
    }

    @Test
    void whereInCollection() {
        int count = 5;
        int total = 0;
        String account = String.valueOf(System.currentTimeMillis());
        for (int i = 0; i < count; i++, total++) {
            customRepository.insert(account);
        }
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < count; i++, total++) {
            ids.add(customRepository.insert(account));
        }
        assertEquals(total, customRepository.count());
        List<User> users = customRepository.findAll(ids, account);
        assertEquals(count, users.size());

    }

    @Test
    void whereInMoreArray() {
        int count = 5;
        int total = 0;
        for (int i = 0; i < count; i++, total++) {
            String account = String.valueOf(System.currentTimeMillis());
            customRepository.insert(account);
        }

        Object[][] values = new Object[count][2];
        for (int i = 0; i < count; i++, total++) {
            String account = String.valueOf(System.currentTimeMillis());
            values[i] = new Object[]{customRepository.insert(account), account};
        }
        assertEquals(total, customRepository.count());
        List<User> users = customRepository.findAll(values);
        assertEquals(count, users.size());
    }

    @Test
    void whereInMoreCollection() {
        int count = 5;
        int total = 0;
        for (int i = 0; i < count; i++, total++) {
            String account = String.valueOf(System.currentTimeMillis());
            customRepository.insert(account);
        }

        List<Object[]> values = new ArrayList<>();
        for (int i = 0; i < count; i++, total++) {
            String account = String.valueOf(System.currentTimeMillis());
            values.add(new Object[]{customRepository.insert(account), account});
        }
        assertEquals(total, customRepository.count());
        List<User> users = customRepository.findAll(values);
        assertEquals(count, users.size());
    }

    @Test
    void whereInThrow() {
        String account = "";
        Long[] array = new Long[0];
        var arrayFailure = assertThrows(InvalidDataAccessApiUsageException.class,
                () -> customRepository.findAll(array, account));
        assertInstanceOf(IllegalArgumentException.class, arrayFailure.getMostSpecificCause());
        assertEquals("SQL WHERE IN doesn't empty value", arrayFailure.getMostSpecificCause().getMessage());
        List<Long> list = new ArrayList<>();
        var listFailure = assertThrows(InvalidDataAccessApiUsageException.class,
                () -> customRepository.findAll(list, account));
        assertInstanceOf(IllegalArgumentException.class, listFailure.getMostSpecificCause());
        assertEquals("SQL WHERE IN doesn't empty value", listFailure.getMostSpecificCause().getMessage());

        Long[] nullArray = null;
        assertThrows(HiSqlException.class, () -> customRepository.findAll(nullArray, account));
        List<Long> nullList = null;
        assertThrows(HiSqlException.class, () -> customRepository.findAll(nullList, account));
    }

    @Test
    void findAllByReplaceSql() {
        int count = 5;
        String account = String.valueOf(System.currentTimeMillis());
        Long id = null;
        for (int i = 0; i < count; i++) {
            id = customRepository.insert(account);
        }
        List<User> users = customRepository.findAll(
                ""
                , id
        );
        assertEquals(count, users.size());
        users = customRepository.findAll(
                "AND id=:id"
                , id
        );
        assertEquals(1, users.size());
    }


    @Test
    void findAllBySqlReplace() {
        int count = 5;
        String account = String.valueOf(System.currentTimeMillis());
        Long id = null;
        for (int i = 0; i < count; i++) {
            id = customRepository.insert(account);
        }

        List<User> users = customRepository.findAll(SqlReplace.of(id, ""));
        assertEquals(count, users.size());
        users = customRepository.findAll(SqlReplace.of(id, "AND id=:id"));
        assertEquals(1, users.size());
        id = null;
        users = customRepository.findAll(SqlReplace.of(id, "AND id=:id"));
        assertEquals(0, users.size());
    }

    @Test
    void findAllByReplacer() {
        int count = 5;
        String account = String.valueOf(System.currentTimeMillis());
        Long id = null;
        for (int i = 0; i < count; i++) {
            id = customRepository.insert(account);
        }
        List<User> result = customRepository.findAll(
                SqlReplacer.create()
                        .add("id", "AND id=:id")
                        .add("id1", "id", "AND id=:id")
                        .add("id2", "id", "AND id=:id")
                , id
        );
        assertEquals(1, result.size());
        List<User> result2 = customRepository.findAll(
                SqlReplacer.create()
                        .add("id", "AND id=:id")
                        .add("id1", "id", "AND id=:id")
                        .add("id2", "id", "AND id=:id")
                , null
        );
        assertEquals(5, result2.size());
    }

    @Test
    void findAllByReplacer2() {
        int count = 5;
        String account = String.valueOf(System.currentTimeMillis());
        Long id = null;
        for (int i = 0; i < count; i++) {
            id = customRepository.insert(account);
        }

        User user = customRepository.findById(id);

        List<User> result = customRepository.findAll2(
                SqlReplacer.create()
                        .add("id", "AND id=:id")
                        .add("id1", "id", "AND id=:id")
                        .add("id2", "user.id", "AND id=:user.id")
                , user
        );
        assertEquals(1, result.size());
        user = null;
        List<User> result2 = customRepository.findAll2(
                SqlReplacer.create()
                        .add("id", "AND id=:id")
                        .add("id1", "id", "AND id=:id")
                        .add("id2", "user.id", "AND id=:id")
                , user
        );
        assertEquals(5, result2.size());
    }

    @Test
    void returnVoid() {
        customRepository.insertVoid("test");
        User user = customRepository.findByAccount("test");
        assertNotNull(user);
        customRepository.updateVoid(user.getId(), "test2");
        user = customRepository.findById(user.getId());
        assertEquals(user.getName(), "test2");
        user.setName("test3");
        customRepository.updateVoid(user);
        user = customRepository.findById(user.getId());
        assertEquals(user.getName(), "test3");
        customRepository.deleteVoid(user);
        assertNull(customRepository.findById(user.getId()));
    }
}
