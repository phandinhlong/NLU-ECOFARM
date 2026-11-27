package jakarta.ecofarm_backend.common.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;


@AllArgsConstructor
@NoArgsConstructor
@Getter
@ToString
public class ChangePasswordRequest {
    @NotBlank(message = "Password must not be blank")
    @Size(max = 72, message = "Password must be at most 72 characters")
    private String password;

    // Phải viết thường: Jackson chỉ suy ra được mutator cho field có tên khớp với
    // getter. Với `ConfirmPassword`, property `confirmPassword` mà frontend gửi bị
    // coi là field lạ và request bị từ chối 400 — khiến cả luồng đặt lại mật khẩu
    // không chạy được. `SignupRequest` đã dùng đúng kiểu viết thường này.
    @NotBlank(message = "Password must not be blank")
    @Size(max = 72, message = "Password must be at most 72 characters")
    private String confirmPassword;
}
