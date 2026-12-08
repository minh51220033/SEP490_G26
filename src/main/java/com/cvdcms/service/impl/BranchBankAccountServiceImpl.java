package com.cvdcms.service.impl;

import com.cvdcms.DTO.BranchBankAccountDTO;
import com.cvdcms.DTO.BranchBankAccountOptionDTO;
import com.cvdcms.DTO.PaymentQrInfoDTO;
import com.cvdcms.entity.Branch;
import com.cvdcms.entity.Invoice;
import com.cvdcms.entity.SystemAuditLog;
import com.cvdcms.entity.vo.BranchBankAccountVO;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.FinancialTransactionRepository;
import com.cvdcms.repository.InvoiceRepository;
import com.cvdcms.repository.SystemAuditLogRepository;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.service.BranchBankAccountService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;

/**
 * [Phân hệ]: Quản lý Tài khoản Ngân hàng Chi nhánh & Sinh mã VietQR
 * [Vai trò]: Service triển khai nghiệp vụ CRUD tài khoản nhận chuyển khoản lưu dưới dạng JSON trên bảng `branches` (`bank_accounts_json`) và sinh link ảnh VietQR động.
 */
@Service
@Transactional
public class BranchBankAccountServiceImpl implements BranchBankAccountService {

    private final BranchRepository branchRepository;
    private final FinancialTransactionRepository financialTransactionRepository;
    private final InvoiceRepository invoiceRepository;
    private final UserRepository userRepository;
    private final SystemAuditLogRepository systemAuditLogRepository;
    private final ObjectMapper objectMapper;

    @Autowired
    public BranchBankAccountServiceImpl(
            BranchRepository branchRepository,
            FinancialTransactionRepository financialTransactionRepository,
            InvoiceRepository invoiceRepository,
            UserRepository userRepository,
            SystemAuditLogRepository systemAuditLogRepository,
            ObjectMapper objectMapper
    ) {
        this.branchRepository = branchRepository;
        this.financialTransactionRepository = financialTransactionRepository;
        this.invoiceRepository = invoiceRepository;
        this.userRepository = userRepository;
        this.systemAuditLogRepository = systemAuditLogRepository;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
    }

    @Override
    public List<BranchBankAccountDTO> getAccountsByBranch(Long branchId) {
        List<Branch> branches;
        if (branchId != null) {
            branches = branchRepository.findById(branchId).map(List::of).orElse(List.of());
        } else {
            branches = branchRepository.findAllByOrderByBranchNameAsc();
        }

        // Tự động cấp accountId cho các bản ghi JSON cũ bị thiếu ID để Sửa/Ngừng/Xóa không bị lỗi /admin/bank-accounts//delete
        long nextId = -1L;
        for (Branch branch : branches) {
            List<BranchBankAccountVO> raw = branch.getBankAccountsSafe();
            boolean mutated = false;
            for (BranchBankAccountVO b : raw) {
                if (b != null && b.getAccountId() == null) {
                    if (nextId < 0) {
                        nextId = nextAccountId();
                    }
                    b.setAccountId(nextId++);
                    mutated = true;
                }
            }
            if (mutated) {
                branch.setBankAccounts(new ArrayList<>(raw));
                branchRepository.saveAndFlush(branch);
            }
        }

        List<BranchBankAccountDTO> dtos = new ArrayList<>();
        for (Branch branch : branches) {
            List<BranchBankAccountVO> sorted = new ArrayList<>(branch.getBankAccountsSafe());
            sorted.sort(accountComparator());
            for (BranchBankAccountVO b : sorted) {
                boolean hasTx = b.getAccountId() != null && financialTransactionRepository.countByBankAccountIdNative(b.getAccountId()) > 0;
                dtos.add(mapToDTO(branch, b, hasTx));
            }
        }
        return dtos;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BranchBankAccountOptionDTO> getActiveAccountOptions(Long branchId) {
        if (branchId == null) {
            return Collections.emptyList();
        }
        Branch branch = branchRepository.findById(branchId).orElse(null);
        if (branch == null) {
            return Collections.emptyList();
        }
        return getActiveAccountsOrdered(branch).stream()
                .map(b -> BranchBankAccountOptionDTO.builder()
                        .accountId(b.getAccountId())
                        .branchId(branch.getBranchId())
                        .bankBin(b.getBankBin())
                        .bankName(b.getBankName())
                        .bankShortName(b.getBankShortName())
                        .accountNumber(b.getAccountNumber())
                        .accountHolderName(b.getAccountHolderName())
                        .isDefault(b.getIsDefault())
                        .build())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BranchBankAccountDTO getAccountById(Long accountId) {
        AccountLookup found = findAccountAcrossBranches(accountId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản ngân hàng ID: " + accountId));
        boolean hasTx = financialTransactionRepository.countByBankAccountIdNative(accountId) > 0;
        return mapToDTO(found.branch(), found.account(), hasTx);
    }

    private void validateAccountDTO(BranchBankAccountDTO dto, Branch targetBranch, Long currentAccountId) {
        if (dto == null) {
            throw new IllegalArgumentException("Dữ liệu tài khoản không được để trống.");
        }
        if (dto.getBranchId() == null) {
            throw new IllegalArgumentException("Vui lòng chọn chi nhánh áp dụng.");
        }
        if (dto.getBankBin() == null || !dto.getBankBin().trim().matches("^[0-9]{6}$")) {
            throw new IllegalArgumentException("Mã BIN ngân hàng phải gồm đúng 6 chữ số theo chuẩn VietQR/Napas (VD: 970436).");
        }
        if (dto.getBankName() == null || dto.getBankName().trim().isEmpty() || dto.getBankName().trim().length() > 100) {
            throw new IllegalArgumentException("Tên ngân hàng không được để trống và tối đa 100 ký tự.");
        }
        if (dto.getBankShortName() != null && dto.getBankShortName().trim().length() > 50) {
            throw new IllegalArgumentException("Tên viết tắt ngân hàng tối đa 50 ký tự.");
        }
        if (dto.getAccountNumber() == null) {
            throw new IllegalArgumentException("Số tài khoản không được để trống.");
        }
        String cleanAccNum = dto.getAccountNumber().trim().replaceAll("\\s+", "");
        if (!cleanAccNum.matches("^[0-9A-Za-z]{6,25}$")) {
            throw new IllegalArgumentException("Số tài khoản ngân hàng phải từ 6 đến 25 ký tự chữ và số (không chứa khoảng trắng hoặc ký tự đặc biệt).");
        }
        if (dto.getAccountHolderName() == null || dto.getAccountHolderName().trim().isEmpty()) {
            throw new IllegalArgumentException("Tên chủ tài khoản không được để trống.");
        }
        String cleanHolder = normalizeAccountHolderName(dto.getAccountHolderName());
        if (cleanHolder.length() < 2) {
            throw new IllegalArgumentException("Tên chủ tài khoản sau khi chuẩn hóa không hợp lệ (phải có ít nhất 2 ký tự chữ cái).");
        }
        if (dto.getNotes() != null && dto.getNotes().trim().length() > 255) {
            throw new IllegalArgumentException("Ghi chú tối đa 255 ký tự.");
        }

        if (targetBranch != null) {
            String cleanBin = dto.getBankBin().trim();
            for (BranchBankAccountVO d : targetBranch.getBankAccountsSafe()) {
                if (cleanBin.equalsIgnoreCase(d.getBankBin())
                        && cleanAccNum.equalsIgnoreCase(d.getAccountNumber())
                        && (currentAccountId == null || !Objects.equals(d.getAccountId(), currentAccountId))) {
                    throw new IllegalArgumentException("Số tài khoản " + cleanAccNum + " của ngân hàng " + dto.getBankName().trim()
                            + " đã tồn tại trong chi nhánh này (ID tài khoản: " + d.getAccountId() + ").");
                }
            }
        }
    }

    @Override
    public BranchBankAccountDTO createAccount(BranchBankAccountDTO dto, Long currentUserId, String ipAddress) {
        if (dto == null || dto.getBranchId() == null) {
            validateAccountDTO(dto, null, null);
        }

        Branch branch = lockOrFindBranch(dto.getBranchId());
        validateAccountDTO(dto, branch, null);

        String cleanBin = dto.getBankBin().trim();
        String cleanAccNum = dto.getAccountNumber().trim().replaceAll("\\s+", "");
        String cleanHolder = normalizeAccountHolderName(dto.getAccountHolderName());

        boolean willBeDefault = Boolean.TRUE.equals(dto.getIsDefault());
        boolean isActive = dto.getIsActive() == null || Boolean.TRUE.equals(dto.getIsActive());

        if (willBeDefault && !isActive) {
            throw new IllegalArgumentException("Không thể đặt tài khoản ngừng hoạt động làm tài khoản mặc định.");
        }

        List<BranchBankAccountVO> accounts = new ArrayList<>(branch.getBankAccountsSafe());
        if (accounts.isEmpty() && isActive) {
            willBeDefault = true;
        }

        if (willBeDefault) {
            for (BranchBankAccountVO acc : accounts) {
                if (Boolean.TRUE.equals(acc.getIsDefault())) {
                    acc.setIsDefault(false);
                }
            }
        }

        LocalDateTime now = LocalDateTime.now();
        BranchBankAccountVO newAcc = BranchBankAccountVO.builder()
                .accountId(nextAccountId())
                .bankBin(cleanBin)
                .bankName(dto.getBankName().trim())
                .bankShortName(dto.getBankShortName() != null ? dto.getBankShortName().trim() : null)
                .accountNumber(cleanAccNum)
                .accountHolderName(cleanHolder)
                .isDefault(willBeDefault)
                .isActive(isActive)
                .notes(dto.getNotes() != null ? dto.getNotes().trim() : null)
                .createdAt(now)
                .updatedAt(now)
                .build();

        accounts.add(newAcc);
        branch.setBankAccounts(accounts);
        branchRepository.saveAndFlush(branch);

        recordAuditLog(currentUserId, branch, "CREATE_BANK_ACCOUNT", newAcc.getAccountId(), null, newAcc, ipAddress);
        return mapToDTO(branch, newAcc, false);
    }

    @Override
    public BranchBankAccountDTO updateAccount(Long accountId, BranchBankAccountDTO dto, Long currentUserId, String ipAddress) {
        if (accountId == null || dto == null) {
            throw new IllegalArgumentException("Dữ liệu cập nhật không hợp lệ.");
        }

        AccountLookup lookup = findAccountAcrossBranches(accountId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản ID: " + accountId));

        Long currentBranchId = lookup.branch().getBranchId();
        Long newBranchId = dto.getBranchId() != null ? dto.getBranchId() : currentBranchId;

        Branch currentBranch;
        Branch targetBranch;
        if (Objects.equals(currentBranchId, newBranchId)) {
            currentBranch = lockOrFindBranch(currentBranchId);
            targetBranch = currentBranch;
        } else {
            Long firstLock = Math.min(currentBranchId, newBranchId);
            Long secondLock = Math.max(currentBranchId, newBranchId);
            Branch b1 = lockOrFindBranch(firstLock);
            Branch b2 = lockOrFindBranch(secondLock);
            currentBranch = Objects.equals(firstLock, currentBranchId) ? b1 : b2;
            targetBranch = Objects.equals(firstLock, newBranchId) ? b1 : b2;
        }

        BranchBankAccountVO account = findInBranch(currentBranch, accountId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản ID: " + accountId));

        validateAccountDTO(dto, targetBranch, accountId);

        boolean hasTx = financialTransactionRepository.countByBankAccountIdNative(accountId) > 0;
        String newAccNum = dto.getAccountNumber().trim().replaceAll("\\s+", "");
        String newBin = dto.getBankBin().trim();
        String newBankName = dto.getBankName().trim();

        if (hasTx) {
            boolean branchChanged = !Objects.equals(newBranchId, currentBranchId);
            boolean accNumChanged = !newAccNum.equalsIgnoreCase(account.getAccountNumber());
            boolean binChanged = !newBin.equalsIgnoreCase(account.getBankBin());
            if (branchChanged || accNumChanged || binChanged) {
                throw new IllegalStateException("Tài khoản này đã phát sinh giao dịch thu tiền trong quá khứ. "
                        + "Không được phép thay đổi số tài khoản, ngân hàng hoặc chi nhánh nhằm bảo toàn lịch sử giao dịch. "
                        + "Vui lòng tạo tài khoản mới để thay thế và ngừng sử dụng tài khoản này.");
            }
        }

        Map<String, Object> oldState = captureState(currentBranch, account);

        boolean willBeActive = Boolean.TRUE.equals(dto.getIsActive());
        boolean willBeDefault = Boolean.TRUE.equals(dto.getIsDefault());
        if (!willBeActive) {
            willBeDefault = false;
        }

        List<BranchBankAccountVO> currentList = new ArrayList<>(currentBranch.getBankAccountsSafe());
        List<BranchBankAccountVO> targetList = Objects.equals(currentBranchId, newBranchId)
                ? currentList
                : new ArrayList<>(targetBranch.getBankAccountsSafe());

        if (!Objects.equals(currentBranchId, newBranchId)) {
            currentList.removeIf(a -> Objects.equals(a.getAccountId(), accountId));
            currentBranch.setBankAccounts(currentList);
            targetList.add(account);
        }

        if (willBeDefault) {
            for (BranchBankAccountVO acc : targetList) {
                if (!Objects.equals(acc.getAccountId(), accountId) && Boolean.TRUE.equals(acc.getIsDefault())) {
                    acc.setIsDefault(false);
                }
            }
            account.setIsDefault(true);
        } else {
            account.setIsDefault(false);
        }

        account.setIsActive(willBeActive);
        account.setBankBin(newBin);
        account.setBankName(newBankName);
        account.setBankShortName(dto.getBankShortName() != null ? dto.getBankShortName().trim() : null);
        account.setAccountNumber(newAccNum);
        account.setAccountHolderName(normalizeAccountHolderName(dto.getAccountHolderName()));
        account.setNotes(dto.getNotes() != null ? dto.getNotes().trim() : null);
        account.setUpdatedAt(LocalDateTime.now());

        targetBranch.setBankAccounts(targetList);
        if (!Objects.equals(currentBranchId, newBranchId)) {
            branchRepository.save(currentBranch);
        }
        branchRepository.saveAndFlush(targetBranch);

        recordAuditLog(currentUserId, targetBranch, "UPDATE_BANK_ACCOUNT", account.getAccountId(), oldState, account, ipAddress);
        return mapToDTO(targetBranch, account, hasTx);
    }

    @Override
    public void toggleAccountStatus(Long accountId, boolean active, Long currentUserId, String ipAddress) {
        AccountLookup lookup = findAccountAcrossBranches(accountId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản ID: " + accountId));
        Branch branch = lockOrFindBranch(lookup.branch().getBranchId());
        List<BranchBankAccountVO> accounts = new ArrayList<>(branch.getBankAccountsSafe());
        BranchBankAccountVO account = accounts.stream()
                .filter(a -> Objects.equals(a.getAccountId(), accountId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản ID: " + accountId));

        Map<String, Object> oldState = captureState(branch, account);

        account.setIsActive(active);
        boolean wasDefault = Boolean.TRUE.equals(account.getIsDefault());
        if (!active && wasDefault) {
            account.setIsDefault(false);
            accounts.stream()
                    .filter(a -> !Objects.equals(a.getAccountId(), accountId) && Boolean.TRUE.equals(a.getIsActive()))
                    .min(accountComparator())
                    .ifPresent(nextDefault -> nextDefault.setIsDefault(true));
        }
        account.setUpdatedAt(LocalDateTime.now());

        branch.setBankAccounts(accounts);
        branchRepository.saveAndFlush(branch);

        recordAuditLog(currentUserId, branch, active ? "ACTIVATE_BANK_ACCOUNT" : "DEACTIVATE_BANK_ACCOUNT",
                account.getAccountId(), oldState, account, ipAddress);
    }

    @Override
    public void setDefaultAccount(Long accountId, Long currentUserId, String ipAddress) {
        AccountLookup lookup = findAccountAcrossBranches(accountId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản ID: " + accountId));
        Branch branch = lockOrFindBranch(lookup.branch().getBranchId());
        List<BranchBankAccountVO> accounts = new ArrayList<>(branch.getBankAccountsSafe());
        BranchBankAccountVO targetAccount = accounts.stream()
                .filter(a -> Objects.equals(a.getAccountId(), accountId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản ID: " + accountId));

        if (!Boolean.TRUE.equals(targetAccount.getIsActive())) {
            throw new IllegalStateException("Tài khoản đang ở trạng thái ngừng sử dụng, không thể đặt làm mặc định.");
        }

        Map<String, Object> oldState = captureState(branch, targetAccount);

        for (BranchBankAccountVO acc : accounts) {
            acc.setIsDefault(Objects.equals(acc.getAccountId(), accountId));
        }
        targetAccount.setUpdatedAt(LocalDateTime.now());

        branch.setBankAccounts(accounts);
        branchRepository.saveAndFlush(branch);

        recordAuditLog(currentUserId, branch, "SET_DEFAULT_BANK_ACCOUNT", targetAccount.getAccountId(), oldState, targetAccount, ipAddress);
    }

    @Override
    public void deleteAccount(Long accountId, Long currentUserId, String ipAddress) {
        AccountLookup lookup = findAccountAcrossBranches(accountId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản ID: " + accountId));
        Branch branch = lockOrFindBranch(lookup.branch().getBranchId());
        List<BranchBankAccountVO> accounts = new ArrayList<>(branch.getBankAccountsSafe());
        BranchBankAccountVO account = accounts.stream()
                .filter(a -> Objects.equals(a.getAccountId(), accountId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản ID: " + accountId));

        boolean hasTx = financialTransactionRepository.countByBankAccountIdNative(accountId) > 0;
        if (hasTx) {
            throw new IllegalStateException("Tài khoản ngân hàng (" + account.getAccountNumber() + " - " + account.getBankName()
                    + ") đã được tham chiếu trong các giao dịch thu tiền trước đây. "
                    + "Tuyệt đối không thể xóa cứng nhằm bảo toàn dữ liệu tài chính. Vui lòng chọn Ngừng sử dụng.");
        }

        Map<String, Object> oldState = captureState(branch, account);
        boolean wasDefault = Boolean.TRUE.equals(account.getIsDefault());
        accounts.removeIf(a -> Objects.equals(a.getAccountId(), accountId));
        if (wasDefault) {
            accounts.stream()
                    .filter(a -> Boolean.TRUE.equals(a.getIsActive()))
                    .min(accountComparator())
                    .ifPresent(nextDefault -> nextDefault.setIsDefault(true));
        }
        branch.setBankAccounts(accounts);
        branchRepository.saveAndFlush(branch);

        recordAuditLog(currentUserId, branch, "DELETE_BANK_ACCOUNT", accountId, oldState, null, ipAddress);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentQrInfoDTO getQrInfo(
            Long branchId,
            Long invoiceId,
            Long profileId,
            Long accountId,
            BigDecimal amount,
            String sessionRef
    ) {
        Invoice inv = null;
        if (invoiceId != null) {
            inv = invoiceRepository.findById(invoiceId).orElse(null);
            if (inv == null) {
                return PaymentQrInfoDTO.builder()
                        .success(false)
                        .errorMessage("Hóa đơn ID " + invoiceId + " không tồn tại trong hệ thống.")
                        .build();
            }
            Long invBranchId = inv.getBranch() != null ? inv.getBranch().getBranchId() : null;
            if (invBranchId == null) {
                return PaymentQrInfoDTO.builder()
                        .success(false)
                        .errorMessage("Hóa đơn ID " + invoiceId + " chưa được liên kết với chi nhánh hợp lệ.")
                        .build();
            }
            if (branchId != null && !branchId.equals(invBranchId)) {
                return PaymentQrInfoDTO.builder()
                        .success(false)
                        .errorMessage("Chi nhánh yêu cầu (ID: " + branchId + ") mâu thuẫn với chi nhánh của hóa đơn (ID: " + invBranchId + ").")
                        .build();
            }
            branchId = invBranchId;
        }

        if (branchId == null) {
            return PaymentQrInfoDTO.builder()
                    .success(false)
                    .errorMessage("Không xác định được chi nhánh nhận tiền.")
                    .build();
        }

        Branch branch = branchRepository.findById(branchId).orElse(null);
        if (branch == null) {
            return PaymentQrInfoDTO.builder()
                    .success(false)
                    .errorMessage("Chi nhánh không tồn tại trong hệ thống.")
                    .build();
        }

        List<BranchBankAccountVO> activeAccounts = getActiveAccountsOrdered(branch);
        if (activeAccounts.isEmpty()) {
            return PaymentQrInfoDTO.builder()
                    .success(false)
                    .branchId(branchId)
                    .branchName(branch.getBranchName())
                    .errorMessage("Chi nhánh " + branch.getBranchName() + " chưa có tài khoản ngân hàng hoạt động để nhận chuyển khoản. Vui lòng liên hệ Quản trị viên (Admin) để cấu hình.")
                    .build();
        }

        List<BranchBankAccountOptionDTO> options = activeAccounts.stream()
                .map(b -> BranchBankAccountOptionDTO.builder()
                        .accountId(b.getAccountId())
                        .branchId(branch.getBranchId())
                        .bankBin(b.getBankBin())
                        .bankName(b.getBankName())
                        .bankShortName(b.getBankShortName())
                        .accountNumber(b.getAccountNumber())
                        .accountHolderName(b.getAccountHolderName())
                        .isDefault(b.getIsDefault())
                        .build())
                .toList();

        BranchBankAccountVO selectedAccount = null;
        if (accountId != null) {
            for (BranchBankAccountVO b : activeAccounts) {
                if (Objects.equals(b.getAccountId(), accountId)) {
                    selectedAccount = b;
                    break;
                }
            }
            if (selectedAccount == null) {
                return PaymentQrInfoDTO.builder()
                        .success(false)
                        .branchId(branchId)
                        .branchName(branch.getBranchName())
                        .errorMessage("Tài khoản ngân hàng ID " + accountId + " không hợp lệ, không thuộc chi nhánh " + branch.getBranchName() + " hoặc đang ngừng hoạt động.")
                        .build();
            }
        } else {
            for (BranchBankAccountVO b : activeAccounts) {
                if (Boolean.TRUE.equals(b.getIsDefault())) {
                    selectedAccount = b;
                    break;
                }
            }
            if (selectedAccount == null) {
                selectedAccount = activeAccounts.get(0);
            }
        }

        BigDecimal qrAmount = amount != null && amount.compareTo(BigDecimal.ZERO) > 0 ? amount : BigDecimal.ZERO;
        String transferContent;
        if (inv != null) {
            String invCode = inv.getInvoiceCode();
            String refCode = sessionRef != null && !sessionRef.trim().isEmpty()
                    ? sessionRef.trim().toUpperCase()
                    : "TT" + System.currentTimeMillis() % 100000;
            transferContent = invCode + " " + refCode;
        } else {
            String pRef = profileId != null ? "TU" + profileId : "TU";
            String refCode = sessionRef != null && !sessionRef.trim().isEmpty()
                    ? sessionRef.trim().toUpperCase()
                    : "REF" + System.currentTimeMillis() % 100000;
            transferContent = pRef + " " + refCode;
        }

        transferContent = sanitizeTransferContent(transferContent);

        if (selectedAccount.getBankBin() == null || selectedAccount.getBankBin().isBlank()
                || selectedAccount.getAccountNumber() == null || selectedAccount.getAccountNumber().isBlank()) {
            return PaymentQrInfoDTO.builder()
                    .success(false)
                    .branchId(branchId)
                    .branchName(branch.getBranchName())
                    .errorMessage("Tài khoản ngân hàng mặc định của chi nhánh đang thiếu Mã BIN hoặc Số tài khoản. Vui lòng cập nhật lại thông tin tài khoản.")
                    .build();
        }

        String encodedContent = URLEncoder.encode(transferContent, StandardCharsets.UTF_8);
        String holderSafe = selectedAccount.getAccountHolderName() != null ? selectedAccount.getAccountHolderName() : "";
        String encodedHolder = URLEncoder.encode(holderSafe, StandardCharsets.UTF_8);
        String qrUrl = String.format(
                "https://img.vietqr.io/image/%s-%s-compact2.png?amount=%s&addInfo=%s&accountName=%s",
                selectedAccount.getBankBin(),
                selectedAccount.getAccountNumber(),
                qrAmount.toPlainString(),
                encodedContent,
                encodedHolder
        );

        return PaymentQrInfoDTO.builder()
                .success(true)
                .accountId(selectedAccount.getAccountId())
                .branchId(branchId)
                .branchName(branch.getBranchName())
                .bankBin(selectedAccount.getBankBin())
                .bankName(selectedAccount.getBankName())
                .bankShortName(selectedAccount.getBankShortName())
                .accountNumber(selectedAccount.getAccountNumber())
                .accountHolderName(selectedAccount.getAccountHolderName())
                .amount(qrAmount)
                .transferContent(transferContent)
                .qrUrl(qrUrl)
                .availableAccounts(options)
                .build();
    }

    private record AccountLookup(Branch branch, BranchBankAccountVO account) {}

    private Optional<AccountLookup> findAccountAcrossBranches(Long accountId) {
        if (accountId == null) {
            return Optional.empty();
        }
        for (Branch branch : branchRepository.findAll()) {
            for (BranchBankAccountVO acc : branch.getBankAccountsSafe()) {
                if (Objects.equals(acc.getAccountId(), accountId)) {
                    return Optional.of(new AccountLookup(branch, acc));
                }
            }
        }
        return Optional.empty();
    }

    private Optional<BranchBankAccountVO> findInBranch(Branch branch, Long accountId) {
        if (branch == null || accountId == null) {
            return Optional.empty();
        }
        return branch.getBankAccountsSafe().stream()
                .filter(a -> Objects.equals(a.getAccountId(), accountId))
                .findFirst();
    }

    private Branch lockOrFindBranch(Long branchId) {
        Branch branch = branchRepository.findByIdForUpdate(branchId).orElse(null);
        if (branch == null) {
            branch = branchRepository.findById(branchId)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh ID: " + branchId));
        }
        return branch;
    }

    private Long nextAccountId() {
        long max = 0L;
        for (Branch b : branchRepository.findAll()) {
            for (BranchBankAccountVO acc : b.getBankAccountsSafe()) {
                if (acc.getAccountId() != null && acc.getAccountId() > max) {
                    max = acc.getAccountId();
                }
            }
        }
        return max + 1L;
    }

    private List<BranchBankAccountVO> getActiveAccountsOrdered(Branch branch) {
        return branch.getBankAccountsSafe().stream()
                .filter(a -> Boolean.TRUE.equals(a.getIsActive()))
                .sorted(accountComparator())
                .toList();
    }

    private Comparator<BranchBankAccountVO> accountComparator() {
        return Comparator
                .comparing((BranchBankAccountVO a) -> !Boolean.TRUE.equals(a.getIsDefault()))
                .thenComparing(a -> a.getCreatedAt() != null ? a.getCreatedAt() : LocalDateTime.MIN, Comparator.reverseOrder());
    }

    private BranchBankAccountDTO mapToDTO(Branch branch, BranchBankAccountVO b, boolean hasTransactions) {
        return BranchBankAccountDTO.builder()
                .accountId(b.getAccountId())
                .branchId(branch != null ? branch.getBranchId() : null)
                .branchName(branch != null ? branch.getBranchName() : "")
                .branchCode(branch != null ? branch.getBranchCode() : "")
                .bankBin(b.getBankBin())
                .bankName(b.getBankName())
                .bankShortName(b.getBankShortName())
                .accountNumber(b.getAccountNumber())
                .accountHolderName(b.getAccountHolderName())
                .isDefault(b.getIsDefault())
                .isActive(b.getIsActive())
                .notes(b.getNotes())
                .createdAt(b.getCreatedAt())
                .updatedAt(b.getUpdatedAt())
                .hasTransactions(hasTransactions)
                .build();
    }

    private String normalizeAccountHolderName(String name) {
        if (name == null) return "";
        String normalized = Normalizer.normalize(name.trim(), Normalizer.Form.NFD);
        Pattern pattern = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");
        String noAccents = pattern.matcher(normalized).replaceAll("").replace('đ', 'd').replace('Đ', 'D');
        return noAccents.toUpperCase().replaceAll("[^A-Z0-9 ]", "").trim();
    }

    private String sanitizeTransferContent(String content) {
        if (content == null) return "THANH TOAN";
        String normalized = Normalizer.normalize(content.trim(), Normalizer.Form.NFD);
        Pattern pattern = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");
        String clean = pattern.matcher(normalized).replaceAll("").replace('đ', 'd').replace('Đ', 'D');
        clean = clean.replaceAll("[^a-zA-Z0-9 ]", "").trim();
        if (clean.length() > 50) {
            clean = clean.substring(0, 50);
        }
        return clean.toUpperCase();
    }

    private Map<String, Object> captureState(Branch branch, BranchBankAccountVO b) {
        if (b == null) return Collections.emptyMap();
        Map<String, Object> map = new HashMap<>();
        map.put("accountId", b.getAccountId());
        map.put("branchId", branch != null ? branch.getBranchId() : null);
        map.put("bankBin", b.getBankBin());
        map.put("bankName", b.getBankName());
        map.put("accountNumber", b.getAccountNumber());
        map.put("accountHolderName", b.getAccountHolderName());
        map.put("isDefault", b.getIsDefault());
        map.put("isActive", b.getIsActive());
        return map;
    }

    private void recordAuditLog(Long userId, Branch branch, String action, Long entityId, Object oldVal, Object newVal, String ipAddress) {
        if (systemAuditLogRepository == null) return;
        try {
            SystemAuditLog log = new SystemAuditLog();
            if (userId != null) {
                userRepository.findById(userId).ifPresent(log::setUser);
            }
            log.setBranch(branch);
            log.setAction(action);
            log.setEntityTable("branches");
            log.setEntityId(entityId);
            if (oldVal != null) {
                log.setOldValuesJson(objectMapper.writeValueAsString(oldVal));
            }
            if (newVal != null) {
                log.setNewValuesJson(objectMapper.writeValueAsString(newVal));
            }
            log.setIpAddress(ipAddress);
            systemAuditLogRepository.save(log);
        } catch (Exception ignored) {
            // Log audit failure must not block business transaction
        }
    }
}
