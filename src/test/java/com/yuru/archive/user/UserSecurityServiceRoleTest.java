package com.yuru.archive.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
 
import java.util.Optional;
 
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
 
/*
  UserSecurityService の権限決定のテスト（2026-11 追加・8段階）。
  権限は site_user.role の値だけで決まり、ユーザー名では決まらないことを確認する。
 */
class UserSecurityServiceRoleTest {
 
    private UserDetails load(String username, UserRole role) {
        SiteUser user = new SiteUser();
        user.setUsername(username);
        user.setPassword("{noop}pw");
        user.setRole(role);
        UserRepository repository = mock(UserRepository.class);
        when(repository.findByUsername(username)).thenReturn(Optional.of(user));
        return new UserSecurityService(repository).loadUserByUsername(username);
    }
 
    private static String authority(UserDetails details) {
        return details.getAuthorities().stream().map(GrantedAuthority::getAuthority).findFirst().orElseThrow();
    }
 
    @Test
    void adminRoleGetsRoleAdmin() {
        assertThat(authority(load("owner", UserRole.ADMIN))).isEqualTo("ROLE_ADMIN");
    }
 
    @Test
    void userRoleGetsRoleUser() {
        assertThat(authority(load("someone", UserRole.USER))).isEqualTo("ROLE_USER");
    }
 
    @Test
    void nullRoleIsTreatedAsUser() {
        assertThat(authority(load("someone", null))).isEqualTo("ROLE_USER");
    }
 
    @Test
    void usernameAdminDoesNotGrantAdmin() {
        assertThat(authority(load("admin", UserRole.USER))).isEqualTo("ROLE_USER");
    }
}