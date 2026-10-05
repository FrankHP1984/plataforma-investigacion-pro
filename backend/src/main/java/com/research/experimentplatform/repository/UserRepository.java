package com.research.experimentplatform.repository;

import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    
    Optional<User> findByEmail(String email);

    Optional<User> findBySupabaseId(String supabaseId);

    long countByRole(UserRole role);

    // Buscador del panel de administracion: por correo o nombre, con filtro opcional de rol.
    @Query("""
            select u from User u
            where (:role is null or u.role = :role)
              and (:q = '' or lower(u.email) like concat('%', :q, '%')
                   or lower(coalesce(u.firstName, '')) like concat('%', :q, '%')
                   or lower(coalesce(u.lastName, '')) like concat('%', :q, '%'))
            """)
    Page<User> searchForAdmin(@Param("q") String query, @Param("role") UserRole role, Pageable pageable);
}
