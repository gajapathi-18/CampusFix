package com.campusfix.CampusFix;

import com.campusfix.CampusFix.repository.ComplaintAttachmentRepository;
import com.campusfix.CampusFix.repository.ComplaintRepository;
import com.campusfix.CampusFix.entity.Complaint;
import com.campusfix.CampusFix.service.ComplaintAttachmentService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ComplaintAttachmentServiceTests {

    @Mock
    private ComplaintAttachmentRepository attachmentRepository;

    @Mock
    private ComplaintRepository complaintRepository;

    @Test
    void acceptsAndSanitizesAValidPngImage() throws IOException {
        ComplaintAttachmentService service =
                new ComplaintAttachmentService(
                        attachmentRepository, complaintRepository);
        MockMultipartFile file = new MockMultipartFile(
                "attachments",
                "..\\evidence.png",
                "image/png",
                createPng());

        List<ComplaintAttachmentService.PreparedAttachment> result =
                service.prepareUploads(List.of(file));

        assertEquals(1, result.size());
        assertEquals("evidence.png", result.get(0).fileName());
        assertEquals("image/png", result.get(0).contentType());
        assertNotNull(ImageIO.read(
                new ByteArrayInputStream(result.get(0).content())));
    }

    @Test
    void rejectsFilesWhoseContentDoesNotMatchTheDeclaredImageType() {
        ComplaintAttachmentService service =
                new ComplaintAttachmentService(
                        attachmentRepository, complaintRepository);
        MockMultipartFile file = new MockMultipartFile(
                "attachments",
                "not-an-image.png",
                "image/png",
                "not an image".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.prepareUploads(List.of(file)));

        assertEquals(400, exception.getStatusCode().value());
    }

    @Test
    void rejectsMoreThanThreePhotos() {
        ComplaintAttachmentService service =
                new ComplaintAttachmentService(
                        attachmentRepository, complaintRepository);
        List<MultipartFile> files = List.of(
                emptyFile(), emptyFile(), emptyFile(), emptyFile());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.prepareUploads(files));

        assertEquals(400, exception.getStatusCode().value());
    }

    @Test
    void storesImagesAndUpdatesTheComplaintAttachmentCount() {
        ComplaintAttachmentService service =
                new ComplaintAttachmentService(
                        attachmentRepository, complaintRepository);
        Complaint complaint = new Complaint();
        complaint.setAttachmentCount(1);
        List<ComplaintAttachmentService.PreparedAttachment> attachments =
                List.of(new ComplaintAttachmentService.PreparedAttachment(
                        "evidence.png", "image/png", new byte[] {1, 2, 3}));

        service.store(complaint, attachments);

        assertEquals(2, complaint.getAttachmentCount());
        verify(attachmentRepository).saveAll(anyList());
        verify(complaintRepository).save(complaint);
    }

    private MockMultipartFile emptyFile() {
        return new MockMultipartFile(
                "attachments", "empty.png", "image/png", new byte[0]);
    }

    private byte[] createPng() throws IOException {
        BufferedImage image = new BufferedImage(
                1, 1, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}
