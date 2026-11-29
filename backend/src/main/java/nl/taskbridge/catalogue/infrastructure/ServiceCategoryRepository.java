package nl.taskbridge.catalogue.infrastructure;

import java.util.List;

import nl.taskbridge.catalogue.domain.ServiceCategory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceCategoryRepository extends JpaRepository<ServiceCategory, String> {

    List<ServiceCategory> findByActiveTrueOrderBySortOrder();
}
