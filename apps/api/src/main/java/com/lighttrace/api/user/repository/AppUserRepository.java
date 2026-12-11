package com.lighttrace.api.user.repository;

import com.lighttrace.api.user.domain.AppUser;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

	Optional<AppUser> findByProviderAndProviderSubject(String provider, String providerSubject);

}
