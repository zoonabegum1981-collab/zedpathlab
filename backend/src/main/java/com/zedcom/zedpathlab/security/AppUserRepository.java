package com.zedcom.zedpathlab.security;
import java.util.*;import org.springframework.data.jpa.repository.*;import org.springframework.data.repository.query.Param;import org.springframework.transaction.annotation.Transactional;
public interface AppUserRepository extends JpaRepository<AppUser,UUID>{
 Optional<AppUser> findByTenantIdAndEmailIgnoreCase(UUID tenantId,String email);
 @Modifying @Transactional
 @Query("update AppUser u set u.tokenVersion = u.tokenVersion + 1 where u.id = :userId and u.tenantId = :tenantId")
 int incrementTokenVersion(@Param("userId") UUID userId,@Param("tenantId") UUID tenantId);
}