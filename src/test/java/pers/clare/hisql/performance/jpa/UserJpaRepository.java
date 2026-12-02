package pers.clare.hisql.performance.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import pers.clare.hisql.data.entity.User;

public interface UserJpaRepository extends JpaRepository<User, Long> {
}
