package zw.epay.core.repository;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*; import zw.epay.core.domain.Device;
public interface DeviceRepository extends JpaRepository<Device,UUID>{Optional<Device> findByUserIdAndDeviceIdentifier(UUID userId,String deviceIdentifier);}
