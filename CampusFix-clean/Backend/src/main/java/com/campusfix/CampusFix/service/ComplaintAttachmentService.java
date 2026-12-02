package com.campusfix.CampusFix.service;

import com.campusfix.CampusFix.dto.ComplaintAttachmentResponse;
import com.campusfix.CampusFix.entity.Complaint;
import com.campusfix.CampusFix.entity.ComplaintAttachment;
import com.campusfix.CampusFix.repository.ComplaintAttachmentRepository;
import com.campusfix.CampusFix.repository.ComplaintRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
@Transactional
public class ComplaintAttachmentService {

    public static final int MAX_ATTACHMENTS = 3;
    public static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024;
    private static final long MAX_IMAGE_PIXELS = 12_000_000L;

    private final ComplaintAttachmentRepository attachmentRepository;
    private final ComplaintRepository complaintRepository;

    public ComplaintAttachmentService(
            ComplaintAttachmentRepository attachmentRepository,
            ComplaintRepository complaintRepository) {
        this.attachmentRepository = attachmentRepository;
        this.complaintRepository = complaintRepository;
    }

    public List<PreparedAttachment> prepareUploads(
            List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            return List.of();
        }
        if (files.size() > MAX_ATTACHMENTS) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A complaint can include at most "
                            + MAX_ATTACHMENTS + " photos");
        }

        List<PreparedAttachment> prepared = new ArrayList<>(files.size());
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Photo files cannot be empty");
            }
            if (file.getSize() > MAX_FILE_SIZE_BYTES) {
                throw new ResponseStatusException(
                        HttpStatus.PAYLOAD_TOO_LARGE,
                        "Each photo must be 5 MB or smaller");
            }

            String contentType = Optional.ofNullable(file.getContentType())
                    .map(value -> value.toLowerCase(Locale.ROOT))
                    .orElse("");
            if (!contentType.equals("image/jpeg")
                    && !contentType.equals("image/png")) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Only JPEG and PNG photos are supported");
            }

            try {
                byte[] sanitizedContent = sanitizeImage(
                        file.getBytes(), contentType);
                prepared.add(new PreparedAttachment(
                        safeFileName(file.getOriginalFilename()),
                        contentType,
                        sanitizedContent));
            } catch (IOException exception) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "The uploaded photo could not be read",
                        exception);
            }
        }
        return List.copyOf(prepared);
    }

    public void store(
            Complaint complaint, List<PreparedAttachment> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return;
        }

        List<ComplaintAttachment> rows = attachments.stream()
                .map(prepared -> {
                    ComplaintAttachment attachment = new ComplaintAttachment();
                    attachment.setComplaint(complaint);
                    attachment.setFileName(prepared.fileName());
                    attachment.setContentType(prepared.contentType());
                    attachment.setContent(prepared.content());
                    return attachment;
                })
                .toList();

        attachmentRepository.saveAll(rows);
        complaint.setAttachmentCount(
                complaint.getAttachmentCount() + rows.size());
        complaintRepository.save(complaint);
    }

    @Transactional(readOnly = true)
    public List<ComplaintAttachmentResponse> getMetadata(Long complaintId) {
        return attachmentRepository
                .findByComplaintIdOrderById(complaintId)
                .stream()
                .map(ComplaintAttachmentResponse::new)
                .toList();
    }

    @Transactional(readOnly = true)
    public AttachmentContent getContent(Long complaintId, Long attachmentId) {
        ComplaintAttachment attachment = attachmentRepository
                .findByIdAndComplaintId(attachmentId, complaintId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Photo not found"));
        return new AttachmentContent(
                attachment.getContentType(), attachment.getContent());
    }

    private byte[] sanitizeImage(byte[] content, String contentType)
            throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(
                new ByteArrayInputStream(content))) {
            if (input == null) {
                throw invalidImage();
            }

            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw invalidImage();
            }

            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                String format = reader.getFormatName()
                        .toLowerCase(Locale.ROOT);
                boolean png = contentType.equals("image/png")
                        && format.equals("png");
                boolean jpeg = contentType.equals("image/jpeg")
                        && (format.equals("jpeg") || format.equals("jpg"));
                if (!png && !jpeg) {
                    throw invalidImage();
                }

                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0
                        || (long) width * height > MAX_IMAGE_PIXELS) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Photos must be smaller than 12 megapixels");
                }

                BufferedImage image = reader.read(0);
                if (image == null) {
                    throw invalidImage();
                }

                ByteArrayOutputStream output = new ByteArrayOutputStream();
                String outputFormat = png ? "png" : "jpg";
                if (!ImageIO.write(image, outputFormat, output)) {
                    throw invalidImage();
                }
                byte[] sanitized = output.toByteArray();
                if (sanitized.length > MAX_FILE_SIZE_BYTES) {
                    throw new ResponseStatusException(
                            HttpStatus.PAYLOAD_TOO_LARGE,
                            "The processed photo exceeds the 5 MB limit");
                }
                return sanitized;
            } finally {
                reader.dispose();
            }
        }
    }

    private String safeFileName(String originalName) {
        if (originalName == null || originalName.isBlank()) {
            return "complaint-photo";
        }
        String normalized = originalName.replace('\\', '/');
        String name = normalized.substring(normalized.lastIndexOf('/') + 1)
                .replaceAll("[\\p{Cntrl}]", "")
                .trim();
        if (name.isEmpty()) {
            return "complaint-photo";
        }
        return name.length() <= 255 ? name : name.substring(0, 255);
    }

    private ResponseStatusException invalidImage() {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "The uploaded file is not a valid JPEG or PNG image");
    }

    public record PreparedAttachment(
            String fileName, String contentType, byte[] content) {
    }

    public record AttachmentContent(String contentType, byte[] content) {
    }
}
