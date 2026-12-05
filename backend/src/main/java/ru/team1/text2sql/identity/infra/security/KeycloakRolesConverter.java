package ru.team1.text2sql.identity.infra.security;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import ru.team1.text2sql.identity.api.UserRole;

/**
 * Преобразует роли realm из {@code realm_access.roles} в полномочия Spring Security.
 * Роли, не относящиеся к сервису, игнорируются.
 */
public class KeycloakRolesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority(UserRole.EMPLOYEE.authority()));
        Collection<?> realmRoles = realmRoles(jwt);
        for (UserRole role : UserRole.values()) {
            if (role != UserRole.EMPLOYEE && realmRoles.contains(role.value())) {
                authorities.add(new SimpleGrantedAuthority(role.authority()));
            }
        }
        return authorities;
    }

    private static Collection<?> realmRoles(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess != null && realmAccess.get("roles") instanceof Collection<?> roles) {
            return roles;
        }
        return List.of();
    }
}
