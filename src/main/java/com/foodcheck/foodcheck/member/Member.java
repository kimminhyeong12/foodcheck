package com.foodcheck.foodcheck.member;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {
    public static final int FREE_CREDITS = 5;
    public static final int PRO_MONTHLY_CREDITS = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String username;

    @Column(nullable = false, unique = true, length = 100)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    // 처음 만들 때 컬럼 이름이 craeted_at으로 생성되어 DB 이름은 그대로 둔다
    @Column(name = "craeted_at", nullable = false)
    private LocalDateTime createdAt;

    // 기존 회원 행이 있어도 컬럼을 추가할 수 있도록 DB 기본값을 둔다
    @ColumnDefault("5")
    @Column(nullable = false)
    private int credits;

    @ColumnDefault("false")
    @Column(nullable = false)
    private boolean pro;

    private LocalDate proNextBillingDate;

    public Member(String username, String email, String passwordHash) {
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
        this.createdAt = LocalDateTime.now();
        this.credits = FREE_CREDITS;
    }

    void changeEmail(String email) {
        this.email = email;
    }

    void changePasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    /** 결제 기능이 생기면 결제 완료 후 호출한다. 지금은 테스트에서만 쓴다. */
    void startPro(LocalDate today) {
        this.pro = true;
        this.credits += PRO_MONTHLY_CREDITS;
        this.proNextBillingDate = today.plusMonths(1);
    }

    void cancelPro() {
        this.pro = false;
        this.proNextBillingDate = null;
    }
}
