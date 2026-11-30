package com.yuru.archive.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
public class SiteUser {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(unique = true)
	private String username;

	private String password;

	@Column(unique = true)
	private String email;
	
    // 🏠 住所関連
	// 郵便番号
    @Column(length = 10)
    private String zipcode;

    // 都道府県
    @Column(length = 50)
    private String address1;

	// 市区町村
    @Column(length = 50)
    private String address2;

    // 町名
    @Column(length = 50)
    private String address3;
    
    // 詳細住所情報
    @Column(length = 255)
    private String addressDetail;
    
    /* 
     2026-11 追加（7段階）: 権限。管理者は sql/AdminRole.sql の UPDATE 文で DB から直接 ADMIN にする。
     列は SQL 側で NOT NULL DEFAULT 'USER'。値が無い（null）場合も USER として扱う。
	*/
    @Enumerated(EnumType.STRING)
    @Column(name= "role", length = 20)
    private UserRole role = UserRole.USER;
}
