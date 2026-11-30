package com.mason.portfolio.modeler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Optional;

import javax.imageio.ImageIO;

import com.mason.core.r2.R2Client;
import com.mason.core.r2.R2ClientProvider;
import com.mason.portfolio.modeler.entity.Modeler;
import com.mason.portfolio.modeler.repository.ModelerRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class ModelerAvatarServiceTest {

    private final ModelerRepository modelerRepository = mock(ModelerRepository.class);
    private final R2ClientProvider r2ClientProvider = mock(R2ClientProvider.class);
    private final R2Client r2Client = mock(R2Client.class);
    private final ModelerAvatarService service = new ModelerAvatarService(modelerRepository, r2ClientProvider);
    private Modeler modeler;

    @BeforeEach
    void setUp() {
        modeler = new Modeler(7L, "모델러");
        modeler.changeAvatar("member/7/avatar-old.jpg");
        when(modelerRepository.findByMemberId(7L)).thenReturn(Optional.of(modeler));
        when(r2ClientProvider.getClient()).thenReturn(r2Client);
        TransactionSynchronizationManager.initSynchronization(); // 트랜잭션 안에서 호출되는 상황 재현
    }

    @AfterEach
    void tearDown() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    @Test
    void 사진을_400정사각형_JPEG로_member_경로에_올리고_키를_바꾼다() throws Exception {
        String key = service.change(7L, imageFile(1200, 800, "png"));

        assertThat(key).startsWith("member/7/avatar-").endsWith(".jpg");
        assertThat(modeler.getAvatarKey()).isEqualTo(key);
        ArgumentCaptor<byte[]> bytes = ArgumentCaptor.forClass(byte[].class);
        verify(r2Client).upload(eq(key), bytes.capture(), eq("image/jpeg"));
        BufferedImage uploaded = ImageIO.read(new ByteArrayInputStream(bytes.getValue()));
        assertThat(uploaded.getWidth()).isEqualTo(400);
        assertThat(uploaded.getHeight()).isEqualTo(400);
    }

    @Test
    void 커밋되면_이전_사진을_지운다() throws Exception {
        String newKey = service.change(7L, imageFile(500, 500, "jpg"));

        complete(TransactionSynchronization.STATUS_COMMITTED);

        verify(r2Client).delete("member/7/avatar-old.jpg");
        verify(r2Client, never()).delete(newKey);
    }

    @Test
    void 롤백되면_방금_올린_사진을_지운다() throws Exception {
        String newKey = service.change(7L, imageFile(500, 500, "jpg"));

        complete(TransactionSynchronization.STATUS_ROLLED_BACK);

        verify(r2Client).delete(newKey);
        verify(r2Client, never()).delete("member/7/avatar-old.jpg");
    }

    @Test
    void 이미지가_아니면_거절하고_업로드하지_않는다() {
        MockMultipartFile text = new MockMultipartFile("file", "a.txt", "text/plain", "hello".getBytes());

        assertThatThrownBy(() -> service.change(7L, text))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("이미지 파일만");
        verify(r2Client, never()).upload(anyString(), any(), anyString());
    }

    private void complete(int status) {
        TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCompletion(status));
    }

    private static MockMultipartFile imageFile(int width, int height, String format) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return new MockMultipartFile("file", "photo." + format, "image/" + format, out.toByteArray());
    }
}
