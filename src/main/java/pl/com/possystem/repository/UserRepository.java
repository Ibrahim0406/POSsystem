package pl.com.possystem.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import pl.com.possystem.entity.Branch;
import pl.com.possystem.entity.Store;
import pl.com.possystem.entity.User;
import pl.com.possystem.domain.UserRole;

import java.util.List;

public interface UserRepository extends JpaRepository<User, Long> {

    User findByEmail(String email);

    @EntityGraph(attributePaths = {"store", "branch", "branch.store"})
    User findWithTenantByEmail(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByFullNameIgnoreCase(String fullName);

    List<User> findByStore(Store store);

    List<User> findByBranchId(Long branchId);

    long countByRole(UserRole role);
}
