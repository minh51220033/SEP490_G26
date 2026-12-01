package com.cvdcms.service;

import com.cvdcms.entity.MedicalAttachment;
import com.cvdcms.entity.Visit;
import com.cvdcms.entity.enums.AttachmentOwnerType;
import com.cvdcms.entity.vo.MedicalAttachmentMetaVO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class EmrAttachmentStorage {
    private final Path sourceRoot;
    private final Path archiveRoot;

    public EmrAttachmentStorage(@Value("${app.upload.dir:uploads}") String uploadRoot,
                                @Value("${app.emr.private-dir:private-uploads/emr}") String privateRoot) {
        sourceRoot = Paths.get(uploadRoot).toAbsolutePath().normalize();
        archiveRoot = Paths.get(privateRoot).toAbsolutePath().normalize();
    }

    public MedicalAttachment archive(Visit visit, Long versionId, MedicalAttachment photo) {
        String caption = photo.getFileMeta() != null ? photo.getFileMeta().getCaption() : null;
        MedicalAttachment attachment = archive(visit, versionId, photo.getFileUrl(), caption);
        attachment.getOrCreateMeta().setSourcePhotoId(photo.getAttachmentId());
        attachment.getOrCreateMeta().setCapturedAt(
                photo.getFileMeta() != null && photo.getFileMeta().getCapturedAt() != null
                        ? photo.getFileMeta().getCapturedAt()
                        : photo.getCreatedAt());
        return attachment;
    }

    public MedicalAttachment archive(Visit visit, Long versionId, String url, String caption) {
        String folder;
        if (url != null && url.startsWith("/uploads/clinical_photos/")) folder = "clinical_photos";
        else if (url != null && url.startsWith("/uploads/nanopix/")) folder = "nanopix";
        else if (url != null && url.startsWith("/uploads/labo/")) folder = "labo";
        else throw new IllegalStateException("Tài liệu chưa nằm trong kho tệp nội bộ: " + url);
        String filename = url.substring(("/uploads/" + folder + "/").length());
        if (filename.isBlank() || filename.contains("/") || filename.contains("\\"))
            throw new IllegalStateException("Đường dẫn ảnh lâm sàng không hợp lệ.");
        Path folderRoot = sourceRoot.resolve(folder);
        Path source = folderRoot.resolve(filename).normalize();
        if (!source.startsWith(folderRoot) || !Files.isRegularFile(source))
            throw new IllegalStateException("Không tìm thấy tài liệu nguồn: " + filename);
        try {
            long size = Files.size(source);
            if (size == 0 || size > 20 * 1024 * 1024)
                throw new IllegalStateException("Ảnh lâm sàng rỗng hoặc vượt quá 20 MB: " + filename);
            byte[] data = Files.readAllBytes(source);
            String mime = Files.probeContentType(source);
            if (!"image/png".equals(mime) && !"image/jpeg".equals(mime) && !"image/webp".equals(mime))
                throw new IllegalStateException("Tệp đính kèm không phải ảnh: " + filename);
            Files.createDirectories(archiveRoot);
            String storageName = UUID.randomUUID() + ".bin";
            Files.write(archiveRoot.resolve(storageName), data, StandardOpenOption.CREATE_NEW);

            MedicalAttachment attachment = new MedicalAttachment();
            attachment.setOwnerType(AttachmentOwnerType.EMR);
            attachment.setOwnerId(versionId != null ? versionId : 0L);
            if (visit != null) {
                attachment.setPatientProfile(visit.getPatientProfile());
                attachment.setVisit(visit);
            }
            attachment.setFileName(filename);
            attachment.setFileUrl(storageName);
            attachment.setFileMeta(MedicalAttachmentMetaVO.builder()
                    .mimeType(mime)
                    .byteSize((long) data.length)
                    .sha256(hash(data))
                    .storageName(storageName)
                    .caption(caption)
                    .build());
            return attachment;
        } catch (IOException ex) { throw new IllegalStateException("Không thể lưu ảnh vào kho EMR.", ex); }
    }

    public byte[] read(MedicalAttachment attachment) {
        try {
            MedicalAttachmentMetaVO meta = attachment.getFileMeta();
            String storageName = meta != null && meta.getStorageName() != null
                    ? meta.getStorageName()
                    : attachment.getFileUrl();
            String expectedSha = meta != null ? meta.getSha256() : null;
            Path path = archiveRoot.resolve(storageName).normalize();
            if (!path.startsWith(archiveRoot)) throw new IllegalStateException("Đường dẫn tệp EMR không hợp lệ.");
            byte[] data = Files.readAllBytes(path);
            if (expectedSha != null && !hash(data).equals(expectedSha)) throw new IllegalStateException("Tệp EMR đã thay đổi nội dung.");
            return data;
        } catch (IOException ex) { throw new IllegalStateException("Không thể đọc tệp EMR.", ex); }
    }

    private String hash(byte[] data) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)); }
        catch (NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }
}
