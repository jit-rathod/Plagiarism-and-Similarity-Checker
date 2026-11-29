package com.myteam.plagiarismchecker;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
/**
 * The single hook where Spring Security asks "who is this username?".
 * We hand back the stored BCrypt hash and the user's role; Spring does the
 * password comparison itself.
 */
@Service
public class AppUserDetailsService implements UserDetailsService 
{
    private final AppUserRepository users;

    public AppUserDetailsService(AppUserRepository users) 
    {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException 
    {
        AppUser user = users.findByUsername(username).orElseThrow(() -> new UsernameNotFoundException("No such user: " + username));

        // roles("TEACHER") becomes the authority ROLE_TEACHER, roles("USER") becomes ROLE_USER
        return User.withUsername(user.getUsername())
                .password(user.getPasswordHash())
                .roles(user.getRole().name())
                .build();
    }
}

