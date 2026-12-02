package pers.clare.hisql.data.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;
import pers.clare.hisql.vo.IdName;

@Getter
@Setter
@Accessors(chain = true)
@NoArgsConstructor
@AllArgsConstructor
@Entity
public class User extends IdName {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, columnDefinition = "varchar(100) default ''")
    private String account;

    @Column(nullable = false, columnDefinition = "varchar(100) default ''")
    private String name;

    @Column(nullable = false, columnDefinition = "varchar(200) default ''")
    private String email;

    @Column(nullable = false, columnDefinition = "int default '1'")
    private Integer count;

    @Column(nullable = false, columnDefinition = "boolean default 'false'")
    private Boolean locked;

    @Column(nullable = false, columnDefinition = "boolean default 'true'")
    private Boolean enabled;

    @Column(nullable = false, name = "update_time", columnDefinition = "bigint default '0'")
    private long updateTime;

    @Column(nullable = false, name = "update_user", columnDefinition = "bigint default '0'")
    private Long updateUser;

    @Column(nullable = false, name = "create_time", updatable = false, columnDefinition = "bigint default '0'")
    private Long createTime;

    @Column(nullable = false, name = "create_user", updatable = false, columnDefinition = "bigint default '0'")
    private Long createUser;
}
