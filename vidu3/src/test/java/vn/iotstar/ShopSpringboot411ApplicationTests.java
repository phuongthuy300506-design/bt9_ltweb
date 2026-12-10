package vn.iotstar;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import vn.iotstar.dto.ProductDTO;
import vn.iotstar.dto.UserDTO;
import vn.iotstar.service.CloudinaryService;
import vn.iotstar.service.CloudinaryUploadResult;
import vn.iotstar.service.EmailService;
import vn.iotstar.service.ProductService;
import vn.iotstar.service.UserService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ShopSpringboot411ApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserService userService;

    @Autowired
    private ProductService productService;

    @MockitoBean
    private EmailService emailService;

    @MockitoBean
    private CloudinaryService cloudinaryService;

    @Test
    void allAuthUserAndProductFlowsAndViewsWork() throws Exception {
        // 0. Render all public auth views
        mockMvc.perform(get("/login")).andExpect(status().isOk()).andExpect(content().string(containsString("Đăng nhập")));
        mockMvc.perform(get("/register")).andExpect(status().isOk()).andExpect(content().string(containsString("Đăng ký")));
        mockMvc.perform(get("/verify-otp").param("email", "sv01@hcmute.edu.vn"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Xác nhận OTP")));
        mockMvc.perform(get("/forgot-password")).andExpect(status().isOk()).andExpect(content().string(containsString("Quên mật khẩu")));
        mockMvc.perform(get("/reset-password")).andExpect(status().isOk()).andExpect(content().string(containsString("Đặt lại mật khẩu")));

        // 1. Register + Resend OTP + Verify OTP + Login + Forgot/Reset Password
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("username", "sv01")
                        .param("email", "sv01@hcmute.edu.vn")
                        .param("fullName", "Sinh Vien 01")
                        .param("password", "123456")
                        .param("confirmPassword", "123456"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/verify-otp?email=sv01%40hcmute.edu.vn"));

        mockMvc.perform(post("/resend-register-otp")
                        .with(csrf())
                        .param("email", "sv01@hcmute.edu.vn"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/verify-otp?email=sv01%40hcmute.edu.vn"));

        ArgumentCaptor<String> otpCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService, atLeastOnce()).sendOtp(eq("sv01@hcmute.edu.vn"), otpCaptor.capture(), eq("Shop - Xác nhận đăng ký tài khoản"));
        String latestRegisterOtp = otpCaptor.getValue();

        mockMvc.perform(post("/verify-otp")
                        .with(csrf())
                        .param("email", "sv01@hcmute.edu.vn")
                        .param("otp", latestRegisterOtp))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(formLogin("/login").user("sv01").password("123456"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));

        mockMvc.perform(post("/forgot-password")
                        .with(csrf())
                        .param("email", "sv01@hcmute.edu.vn"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/reset-password"));

        ArgumentCaptor<String> resetOtpCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendOtp(eq("sv01@hcmute.edu.vn"), resetOtpCaptor.capture(), eq("Shop - OTP đặt lại mật khẩu"));

        mockMvc.perform(post("/reset-password")
                        .with(csrf())
                        .param("email", "sv01@hcmute.edu.vn")
                        .param("otp", resetOtpCaptor.getValue())
                        .param("password", "654321")
                        .param("confirmPassword", "654321"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(formLogin("/login").user("sv01").password("654321"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));

        // 2. Admin login + full User CRUD + search + pagination + count
        MvcResult loginResult = mockMvc.perform(formLogin("/login").user("admin").password("123456"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andReturn();
        MockHttpSession adminSession = (MockHttpSession) loginResult.getRequest().getSession(false);

        mockMvc.perform(get("/users/create").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Thêm User")));

        mockMvc.perform(post("/users/create")
                        .session(adminSession)
                        .with(csrf())
                        .param("username", "sv02")
                        .param("email", "sv02@hcmute.edu.vn")
                        .param("fullName", "Sinh Vien 02")
                        .param("roleName", "ROLE_USER")
                        .param("enabled", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/users"));

        UserDTO sv02 = userService.findAll("sv02", 0, 10).getContent().get(0);
        mockMvc.perform(get("/users/edit/" + sv02.getId()).session(adminSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sửa User")));

        mockMvc.perform(post("/users/edit/" + sv02.getId())
                        .session(adminSession)
                        .with(csrf())
                        .param("username", "sv02")
                        .param("email", "sv02@hcmute.edu.vn")
                        .param("fullName", "Sinh Vien 02 Updated")
                        .param("roleName", "ROLE_USER")
                        .param("enabled", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/users"));

        mockMvc.perform(get("/users").session(adminSession).param("keyword", "sv02"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sinh Vien 02 Updated")));

        // 3. Full Product CRUD + Cloudinary + search + pagination + user productCount
        when(cloudinaryService.upload(any()))
                .thenReturn(new CloudinaryUploadResult("https://res.cloudinary.com/demo/image/upload/v1/sample.jpg", "shop/products/sample"));

        mockMvc.perform(get("/products/create").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Thêm Product")));

        MockMultipartFile imageFile = new MockMultipartFile("image", "sample.jpg", "image/jpeg", new byte[]{1, 2, 3});
        mockMvc.perform(multipart("/products/create")
                        .file(imageFile)
                        .session(adminSession)
                        .with(csrf())
                        .param("name", "Laptop Test")
                        .param("description", "Mo ta san pham")
                        .param("price", "15000000"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/products"));

        ProductDTO createdProduct = productService.findAll("Laptop", 0, 10).getContent().get(0);
        assertThat(createdProduct.getUsername()).isEqualTo("admin");

        UserDTO adminDto = userService.findAll("admin", 0, 10).getContent().get(0);
        assertThat(adminDto.getProductCount()).isEqualTo(1L);

        mockMvc.perform(get("/products/edit/" + createdProduct.getId()).session(adminSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sửa Product")));

        mockMvc.perform(multipart("/products/edit/" + createdProduct.getId())
                        .session(adminSession)
                        .with(csrf())
                        .param("id", String.valueOf(createdProduct.getId()))
                        .param("name", "Laptop Test Updated")
                        .param("description", "Mo ta moi")
                        .param("price", "16000000"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/products"));

        mockMvc.perform(get("/products").session(adminSession).param("keyword", "Updated"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Laptop Test Updated")));

        mockMvc.perform(get("/").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Total Users")))
                .andExpect(content().string(containsString("Total Products")));

        // 4. Delete product, delete sv02 user, logout
        mockMvc.perform(post("/products/delete/" + createdProduct.getId())
                        .session(adminSession)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/products"));
        verify(cloudinaryService).delete("shop/products/sample");

        mockMvc.perform(post("/users/delete/" + sv02.getId())
                        .session(adminSession)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/users"));

        mockMvc.perform(post("/logout").session(adminSession).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?logout=true"));
    }
}
