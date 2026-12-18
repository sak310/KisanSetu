package com.kisansetu.service;

import com.kisansetu.entity.*;
import com.kisansetu.exception.BadRequestException;
import com.kisansetu.exception.ResourceNotFoundException;
import com.kisansetu.repository.*;
import com.kisansetu.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CommunicationService {

    private static final Set<String> ALLOWED_CATEGORIES = new HashSet<>(Arrays.asList(
            "TECHNICAL_ISSUE", "FARMING_SUPPORT", "FEEDBACK", "GENERAL_QUERY"
    ));

    private static final Set<String> ALLOWED_STATUSES = new HashSet<>(Arrays.asList(
            "OPEN", "IN_PROGRESS", "RESOLVED"
    ));

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SupportTicketRepository ticketRepository;

    @Autowired
    private SupportMessageRepository messageRepository;

    @Autowired
    private AppNotificationRepository notificationRepository;

    @Autowired
    private AdminAuditLogRepository auditLogRepository;

    private Farmer requireFarmer(Long userId) {
        return farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));
    }

    @Transactional
    public Map<String, Object> createFarmerTicket(Long userId, String subjectRaw, String categoryRaw, String bodyRaw) {
        Farmer farmer = requireFarmer(userId);
        User user = farmer.getUser();

        String subject = validateText(subjectRaw, 2, 160, "Subject must be between 2 and 160 characters.");
        String body = validateText(bodyRaw, 2, 3000, "Message body must be between 2 and 3000 characters.");
        String category = normalizeCategory(categoryRaw);

        LocalDateTime now = LocalDateTime.now();
        SupportTicket ticket = new SupportTicket();
        ticket.setFarmer(farmer);
        ticket.setSubject(subject);
        ticket.setCategory(category);
        ticket.setStatus("OPEN");
        ticket.setAdminUnread(true);
        ticket.setFarmerUnread(false);
        ticket.setLastMessagePreview(preview(body));
        ticket.setLastReplyBy(user.getFullName());
        ticket.setLastMessageAt(now);
        SupportTicket savedTicket = ticketRepository.save(ticket);

        SupportMessage msg = new SupportMessage();
        msg.setTicket(savedTicket);
        msg.setSenderUserId(user.getId());
        msg.setSenderRole("FARMER");
        msg.setSenderName(user.getFullName());
        msg.setBody(body);
        SupportMessage savedMsg = messageRepository.save(msg);

        notifyActiveAdmins(
                savedTicket,
                user,
                "FARMER_MESSAGE",
                "NEW_TICKET_" + savedTicket.getId(),
                "New Farmer Message: " + subject,
                "शेतकऱ्याचा नवीन संदेश: " + subject,
                "किसान का नया संदेश: " + subject,
                user.getFullName() + " (@" + user.getUsername() + ") sent a " + humanCategoryEn(category) + " request.",
                user.getFullName() + " (@" + user.getUsername() + ") यांनी नवीन संदेश पाठवला आहे.",
                user.getFullName() + " (@" + user.getUsername() + ") ने नया संदेश भेजा है।"
        );

        return toTicketDetailMap(savedTicket, Collections.singletonList(savedMsg));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getFarmerTickets(Long userId) {
        Farmer farmer = requireFarmer(userId);
        List<SupportTicket> list = ticketRepository.findByFarmerIdOrderByLastMessageAtDesc(farmer.getId());
        return list.stream().map(t -> {
            List<SupportMessage> msgs = messageRepository.findByTicketIdOrderByCreatedAtAscIdAsc(t.getId());
            return toTicketSummaryMap(t, msgs);
        }).collect(Collectors.toList());
    }

    @Transactional
    public Map<String, Object> getFarmerTicketDetail(Long userId, Long ticketId) {
        Farmer farmer = requireFarmer(userId);
        SupportTicket ticket = ticketRepository.findByIdAndFarmerId(ticketId, farmer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("MessageThread", "id", ticketId));
        if (Boolean.TRUE.equals(ticket.getFarmerUnread())) {
            ticket.setFarmerUnread(false);
            ticketRepository.save(ticket);
        }
        List<SupportMessage> msgs = messageRepository.findByTicketIdOrderByCreatedAtAscIdAsc(ticket.getId());
        return toTicketDetailMap(ticket, msgs);
    }

    @Transactional
    public Map<String, Object> replyAsFarmer(Long userId, Long ticketId, String bodyRaw) {
        Farmer farmer = requireFarmer(userId);
        User user = farmer.getUser();
        SupportTicket ticket = ticketRepository.findByIdAndFarmerId(ticketId, farmer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("MessageThread", "id", ticketId));

        String body = validateText(bodyRaw, 1, 3000, "Reply message cannot be empty.");

        SupportMessage msg = new SupportMessage();
        msg.setTicket(ticket);
        msg.setSenderUserId(user.getId());
        msg.setSenderRole("FARMER");
        msg.setSenderName(user.getFullName());
        msg.setBody(body);
        SupportMessage savedMsg = messageRepository.save(msg);

        ticket.setAdminUnread(true);
        ticket.setFarmerUnread(false);
        ticket.setLastMessagePreview(preview(body));
        ticket.setLastReplyBy(user.getFullName());
        ticket.setLastMessageAt(LocalDateTime.now());
        if ("RESOLVED".equalsIgnoreCase(ticket.getStatus())) {
            ticket.setStatus("OPEN");
        }
        ticketRepository.save(ticket);

        notifyActiveAdmins(
                ticket,
                user,
                "FARMER_MESSAGE",
                "FARMER_MSG_" + savedMsg.getId(),
                "Follow-up Reply: " + ticket.getSubject(),
                "शेतकऱ्याचे उत्तर: " + ticket.getSubject(),
                "किसान का जवाब: " + ticket.getSubject(),
                user.getFullName() + " (@" + user.getUsername() + "): " + preview(body),
                user.getFullName() + " (@" + user.getUsername() + "): " + preview(body),
                user.getFullName() + " (@" + user.getUsername() + "): " + preview(body)
        );

        List<SupportMessage> msgs = messageRepository.findByTicketIdOrderByCreatedAtAscIdAsc(ticket.getId());
        return toTicketDetailMap(ticket, msgs);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listAdminTickets(
            String search,
            String category,
            String status,
            String fromDateStr,
            String toDateStr,
            int page,
            int size) {
        String qSearch = search != null ? search.trim() : "";
        String qCat = (category != null && !"ALL".equalsIgnoreCase(category.trim()) && !category.trim().isEmpty())
                ? normalizeCategory(category) : "";
        String qStatus = (status != null && !"ALL".equalsIgnoreCase(status.trim()) && !status.trim().isEmpty())
                ? normalizeStatus(status) : "";

        LocalDateTime fromDt = parseDateStart(fromDateStr);
        LocalDateTime toDt = parseDateEnd(toDateStr);

        PageRequest pr = PageRequest.of(
                Math.max(0, page),
                Math.min(50, Math.max(1, size)),
                Sort.by(Sort.Direction.DESC, "lastMessageAt")
        );
        Page<SupportTicket> ticketPage = ticketRepository.searchTicketsForAdmin(qSearch, qCat, qStatus, fromDt, toDt, pr);
        List<Map<String, Object>> items = ticketPage.getContent().stream().map(t -> {
            List<SupportMessage> msgs = messageRepository.findByTicketIdOrderByCreatedAtAscIdAsc(t.getId());
            return toTicketSummaryMap(t, msgs);
        }).collect(Collectors.toList());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("content", items);
        out.put("page", ticketPage.getNumber());
        out.put("size", ticketPage.getSize());
        out.put("totalElements", ticketPage.getTotalElements());
        out.put("totalPages", ticketPage.getTotalPages());
        out.put("unreadTicketsCount", ticketRepository.countByAdminUnreadTrue());
        return out;
    }

    @Transactional
    public Map<String, Object> getAdminTicketDetail(Long ticketId) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("MessageThread", "id", ticketId));
        if (Boolean.TRUE.equals(ticket.getAdminUnread())) {
            ticket.setAdminUnread(false);
            ticketRepository.save(ticket);
        }
        List<SupportMessage> msgs = messageRepository.findByTicketIdOrderByCreatedAtAscIdAsc(ticket.getId());
        return toTicketDetailMap(ticket, msgs);
    }

    @Transactional
    public Map<String, Object> replyAsAdmin(UserPrincipal admin, Long ticketId, String bodyRaw, String nextStatusRaw, String ip) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("MessageThread", "id", ticketId));
        String body = validateText(bodyRaw, 1, 3000, "Admin reply cannot be empty.");

        User adminUser = userRepository.findById(admin.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", admin.getId()));

        String status = (nextStatusRaw != null && !nextStatusRaw.trim().isEmpty())
                ? normalizeStatus(nextStatusRaw)
                : ("OPEN".equalsIgnoreCase(ticket.getStatus()) ? "IN_PROGRESS" : ticket.getStatus());

        SupportMessage msg = new SupportMessage();
        msg.setTicket(ticket);
        msg.setSenderUserId(adminUser.getId());
        msg.setSenderRole("ADMIN");
        msg.setSenderName(adminUser.getFullName());
        msg.setBody(body);
        SupportMessage savedMsg = messageRepository.save(msg);

        ticket.setStatus(status);
        ticket.setAdminUnread(false);
        ticket.setFarmerUnread(true);
        ticket.setLastMessagePreview(preview(body));
        ticket.setLastReplyBy(adminUser.getFullName());
        ticket.setLastMessageAt(LocalDateTime.now());
        ticketRepository.save(ticket);

        User farmerUser = ticket.getFarmer().getUser();
        createUniqueNotification(
                farmerUser,
                "FARMER",
                "ADMIN_REPLY",
                "ADMIN_MSG_" + savedMsg.getId(),
                "Admin Replied: " + ticket.getSubject(),
                "अ‍ॅडमिनचे उत्तर: " + ticket.getSubject(),
                "एडमिन का जवाब: " + ticket.getSubject(),
                "Status: " + status + " — " + preview(body),
                "स्थिती: " + statusMr(status) + " — " + preview(body),
                "स्थिति: " + statusHi(status) + " — " + preview(body),
                "messages.html?ticketId=" + ticket.getId(),
                ticket.getId()
        );

        recordAudit(admin, "REPLY_FARMER_MESSAGE", "SUPPORT_TICKET", String.valueOf(ticket.getId()),
                "Replied to ticket #" + ticket.getId() + " (" + status + ")", ip);

        List<SupportMessage> msgs = messageRepository.findByTicketIdOrderByCreatedAtAscIdAsc(ticket.getId());
        return toTicketDetailMap(ticket, msgs);
    }

    @Transactional
    public Map<String, Object> updateTicketStatusAsAdmin(UserPrincipal admin, Long ticketId, String nextStatusRaw, String ip) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("MessageThread", "id", ticketId));
        String status = normalizeStatus(nextStatusRaw);
        if (!status.equalsIgnoreCase(ticket.getStatus())) {
            ticket.setStatus(status);
            ticket.setFarmerUnread(true);
            ticketRepository.save(ticket);

            User farmerUser = ticket.getFarmer().getUser();
            createUniqueNotification(
                    farmerUser,
                    "FARMER",
                    "TICKET_STATUS_UPDATE",
                    "TICKET_STATUS_" + ticket.getId() + "_" + status + "_" + System.currentTimeMillis(),
                    "Request Status Updated: " + ticket.getSubject(),
                    "तक्रार/संदेश स्थिती बदलली: " + ticket.getSubject(),
                    "संदेश स्थिति अपडेट हुई: " + ticket.getSubject(),
                    "Your request is now marked as " + status + ".",
                    "तुमचा संदेश आता '" + statusMr(status) + "' स्थितीत आहे.",
                    "आपका संदेश अब '" + statusHi(status) + "' स्थिति में है।",
                    "messages.html?ticketId=" + ticket.getId(),
                    ticket.getId()
            );

            recordAudit(admin, "UPDATE_TICKET_STATUS", "SUPPORT_TICKET", String.valueOf(ticket.getId()),
                    "Updated ticket #" + ticket.getId() + " status to " + status, ip);
        }
        List<SupportMessage> msgs = messageRepository.findByTicketIdOrderByCreatedAtAscIdAsc(ticket.getId());
        return toTicketDetailMap(ticket, msgs);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getNotificationsForUser(Long userId) {
        List<AppNotification> list = notificationRepository.findTop50ByRecipientUserIdOrderByCreatedAtDescIdDesc(userId);
        long unread = notificationRepository.countByRecipientUserIdAndIsReadFalse(userId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("unreadCount", unread);
        out.put("notifications", list.stream().map(this::toNotificationMap).collect(Collectors.toList()));
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getUnreadCountForUser(Long userId) {
        long unread = notificationRepository.countByRecipientUserIdAndIsReadFalse(userId);
        return Collections.singletonMap("unreadCount", unread);
    }

    @Transactional
    public Map<String, Object> markNotificationRead(Long userId, Long notificationId) {
        AppNotification n = notificationRepository.findByIdAndRecipientUserId(notificationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", notificationId));
        if (!Boolean.TRUE.equals(n.getIsRead())) {
            n.setIsRead(true);
            n.setReadAt(LocalDateTime.now());
            notificationRepository.save(n);
        }
        long unread = notificationRepository.countByRecipientUserIdAndIsReadFalse(userId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("notification", toNotificationMap(n));
        out.put("unreadCount", unread);
        return out;
    }

    @Transactional
    public Map<String, Object> markAllNotificationsRead(Long userId) {
        List<AppNotification> unreadList = notificationRepository.findByRecipientUserIdAndIsReadFalse(userId);
        LocalDateTime now = LocalDateTime.now();
        for (AppNotification n : unreadList) {
            n.setIsRead(true);
            n.setReadAt(now);
        }
        if (!unreadList.isEmpty()) {
            notificationRepository.saveAll(unreadList);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("markedCount", unreadList.size());
        out.put("unreadCount", 0L);
        return out;
    }

    private void notifyActiveAdmins(
            SupportTicket ticket,
            User senderFarmer,
            String type,
            String baseEventKey,
            String titleEn,
            String titleMr,
            String titleHi,
            String msgEn,
            String msgMr,
            String msgHi) {
        List<User> admins = userRepository.findByRoleIgnoreCaseAndActiveTrue("ADMIN");
        for (User adminUser : admins) {
            createUniqueNotification(
                    adminUser,
                    "ADMIN",
                    type,
                    baseEventKey + "_U" + adminUser.getId(),
                    titleEn,
                    titleMr,
                    titleHi,
                    msgEn,
                    msgMr,
                    msgHi,
                    "messages.html?ticketId=" + ticket.getId(),
                    ticket.getId()
            );
        }
    }

    public void notifyAdmins(
            String type,
            String baseEventKey,
            String titleEn,
            String titleMr,
            String titleHi,
            String msgEn,
            String msgMr,
            String msgHi,
            String linkUrl,
            Long referenceId) {
        List<User> admins = userRepository.findByRoleIgnoreCaseAndActiveTrue("ADMIN");
        for (User adminUser : admins) {
            createUniqueNotification(
                    adminUser,
                    "ADMIN",
                    type,
                    baseEventKey + "_U" + adminUser.getId(),
                    titleEn,
                    titleMr,
                    titleHi,
                    msgEn,
                    msgMr,
                    msgHi,
                    linkUrl,
                    referenceId
            );
        }
    }

    public void createUniqueNotification(
            User recipient,
            String role,
            String type,
            String eventKey,
            String titleEn,
            String titleMr,
            String titleHi,
            String msgEn,
            String msgMr,
            String msgHi,
            String linkUrl,
            Long referenceTicketId) {
        if (recipient == null) return;
        if (eventKey != null && notificationRepository.existsByRecipientUserIdAndEventKey(recipient.getId(), eventKey)) {
            return;
        }
        AppNotification n = new AppNotification();
        n.setRecipientUser(recipient);
        n.setRecipientRole(role);
        n.setType(type);
        n.setEventKey(eventKey);
        n.setTitleEn(titleEn);
        n.setTitleMr(titleMr);
        n.setTitleHi(titleHi);
        n.setMessageEn(msgEn);
        n.setMessageMr(msgMr);
        n.setMessageHi(msgHi);
        n.setLinkUrl(linkUrl);
        n.setReferenceTicketId(referenceTicketId);
        n.setIsRead(false);
        notificationRepository.save(n);
    }

    private Map<String, Object> toTicketSummaryMap(SupportTicket t, List<SupportMessage> msgs) {
        Farmer f = t.getFarmer();
        User u = f.getUser();
        String latestAdminReply = null;
        for (int i = msgs.size() - 1; i >= 0; i--) {
            if ("ADMIN".equalsIgnoreCase(msgs.get(i).getSenderRole())) {
                latestAdminReply = msgs.get(i).getBody();
                break;
            }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId());
        m.put("farmerId", f.getId());
        m.put("farmerName", u.getFullName());
        m.put("farmerUsername", u.getUsername());
        m.put("farmerDistrict", f.getDistrict());
        m.put("subject", t.getSubject());
        m.put("category", t.getCategory());
        m.put("status", t.getStatus());
        m.put("adminUnread", Boolean.TRUE.equals(t.getAdminUnread()));
        m.put("farmerUnread", Boolean.TRUE.equals(t.getFarmerUnread()));
        m.put("lastMessagePreview", t.getLastMessagePreview());
        m.put("lastReplyBy", t.getLastReplyBy());
        m.put("latestAdminReply", latestAdminReply);
        m.put("messageCount", msgs.size());
        m.put("createdAt", t.getCreatedAt());
        m.put("updatedAt", t.getUpdatedAt());
        m.put("lastMessageAt", t.getLastMessageAt());
        return m;
    }

    private Map<String, Object> toTicketDetailMap(SupportTicket t, List<SupportMessage> msgs) {
        Map<String, Object> m = toTicketSummaryMap(t, msgs);
        m.put("messages", msgs.stream().map(msg -> {
            Map<String, Object> mm = new LinkedHashMap<>();
            mm.put("id", msg.getId());
            mm.put("senderRole", msg.getSenderRole());
            mm.put("senderName", msg.getSenderName());
            mm.put("body", msg.getBody());
            mm.put("createdAt", msg.getCreatedAt());
            return mm;
        }).collect(Collectors.toList()));
        return m;
    }

    private Map<String, Object> toNotificationMap(AppNotification n) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", n.getId());
        m.put("type", n.getType());
        m.put("titleEn", n.getTitleEn());
        m.put("titleMr", n.getTitleMr());
        m.put("titleHi", n.getTitleHi());
        m.put("messageEn", n.getMessageEn());
        m.put("messageMr", n.getMessageMr());
        m.put("messageHi", n.getMessageHi());
        m.put("linkUrl", n.getLinkUrl());
        m.put("referenceTicketId", n.getReferenceTicketId());
        m.put("read", Boolean.TRUE.equals(n.getIsRead()));
        m.put("createdAt", n.getCreatedAt());
        m.put("readAt", n.getReadAt());
        return m;
    }

    private void recordAudit(UserPrincipal admin, String actionType, String targetType, String targetId, String details, String ip) {
        AdminAuditLog entry = new AdminAuditLog();
        entry.setAdminUserId(admin != null ? admin.getId() : 0L);
        entry.setAdminUsername(admin != null ? admin.getUsername() : "system");
        entry.setActionType(actionType);
        entry.setTargetType(targetType);
        entry.setTargetId(targetId);
        entry.setDetails(details);
        entry.setIpAddress(ip);
        auditLogRepository.save(entry);
    }

    private String validateText(String raw, int minLen, int maxLen, String errMsg) {
        String clean = raw != null ? raw.trim() : "";
        if (clean.length() < minLen || clean.length() > maxLen) {
            throw new BadRequestException(errMsg);
        }
        return clean;
    }

    private String normalizeCategory(String raw) {
        String s = raw != null ? raw.trim().toUpperCase().replace(' ', '_').replace('-', '_') : "GENERAL_QUERY";
        if (!ALLOWED_CATEGORIES.contains(s)) {
            throw new BadRequestException("Invalid category. Allowed: TECHNICAL_ISSUE, FARMING_SUPPORT, FEEDBACK, GENERAL_QUERY.");
        }
        return s;
    }

    private String normalizeStatus(String raw) {
        String s = raw != null ? raw.trim().toUpperCase().replace(' ', '_').replace('-', '_') : "OPEN";
        if (!ALLOWED_STATUSES.contains(s)) {
            throw new BadRequestException("Invalid status. Allowed: OPEN, IN_PROGRESS, RESOLVED.");
        }
        return s;
    }

    private String humanCategoryEn(String cat) {
        if ("TECHNICAL_ISSUE".equals(cat)) return "Technical Issue";
        if ("FARMING_SUPPORT".equals(cat)) return "Farming Support";
        if ("FEEDBACK".equals(cat)) return "Feedback";
        return "General Query";
    }

    private String statusMr(String st) {
        if ("IN_PROGRESS".equals(st)) return "सुरू आहे";
        if ("RESOLVED".equals(st)) return "सोडवले";
        return "प्रलंबित";
    }

    private String statusHi(String st) {
        if ("IN_PROGRESS".equals(st)) return "प्रगति पर";
        if ("RESOLVED".equals(st)) return "सुलझा हुआ";
        return "खुला";
    }

    private String preview(String s) {
        if (s == null) return "";
        String t = s.trim().replaceAll("\\s+", " ");
        return t.length() > 220 ? t.substring(0, 217) + "..." : t;
    }

    private LocalDateTime parseDateStart(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            return LocalDate.parse(raw.trim()).atStartOfDay();
        } catch (Exception e) {
            throw new BadRequestException("Invalid fromDate format (expected YYYY-MM-DD).");
        }
    }

    private LocalDateTime parseDateEnd(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            return LocalDate.parse(raw.trim()).atTime(LocalTime.MAX);
        } catch (Exception e) {
            throw new BadRequestException("Invalid toDate format (expected YYYY-MM-DD).");
        }
    }
}
