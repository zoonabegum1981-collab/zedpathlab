package com.zedcom.zedpathlab.security;
import java.util.*;import org.springframework.data.jpa.repository.JpaRepository;
public interface AppUserRepository extends JpaRepository<AppUser,UUID>{Optional<AppUser> findByTenantIdAndEmailIgnoreCase(UUID tenantId,String email);}