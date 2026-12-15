package com.justwatch.api.controller;

import com.justwatch.api.dto.SupportDtos.StaffDto;
import com.justwatch.api.dto.SupportDtos.StaffRoleDto;
import com.justwatch.api.dto.SupportDtos.TicketDetailDto;
import com.justwatch.api.dto.SupportDtos.TicketDto;
import com.justwatch.api.model.SupportCategory;
import com.justwatch.api.model.SupportStatus;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.StaffRoleService;
import com.justwatch.api.service.SupportService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Destek ekibi (ADMIN / SUPERADMIN) uçları. /api/admin/** zaten yalnızca bu rollere
 * açık; hangi talebin görüleceğine SupportService ekip unvanlarına bakarak karar verir.
 */
@RestController
@RequestMapping("/api/admin/support")
public class AdminSupportController {

    private final SupportService supportService;
    private final StaffRoleService staffRoleService;
    private final CurrentUserService currentUserService;

    public AdminSupportController(SupportService supportService, StaffRoleService staffRoleService,
                                  CurrentUserService currentUserService) {
        this.supportService = supportService;
        this.staffRoleService = staffRoleService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/tickets")
    public Page<TicketDto> tickets(@RequestParam(required = false) SupportStatus status,
                                   @RequestParam(required = false) SupportCategory category,
                                   @RequestParam(defaultValue = "0") int page,
                                   @RequestParam(defaultValue = "20") int size) {
        return supportService.staffTickets(currentUserService.getCurrentUserId(), status, category, page, size);
    }

    @GetMapping("/tickets/open-count")
    public Map<String, Long> openCount() {
        return Map.of("count", supportService.staffOpenCount(currentUserService.getCurrentUserId()));
    }

    @GetMapping("/tickets/{id}")
    public TicketDetailDto ticket(@PathVariable Long id) {
        return supportService.staffTicket(currentUserService.getCurrentUserId(), id);
    }

    @PostMapping("/tickets/{id}/messages")
    public TicketDetailDto reply(@PathVariable Long id, @Valid @RequestBody SupportController.ReplyRequest request) {
        return supportService.staffReply(currentUserService.getCurrentUserId(), id, request.message());
    }

    @PostMapping("/tickets/{id}/close")
    public TicketDetailDto close(@PathVariable Long id) {
        return supportService.staffClose(currentUserService.getCurrentUserId(), id);
    }

    @GetMapping("/my-categories")
    public List<String> myCategories() {
        return supportService.myStaffCategories(currentUserService.getCurrentUserId());
    }

    // ------------------------------------------------------------ ekip unvanları

    /** Ekip unvanları; her ekip üyesi görebilir, değiştirmek site yöneticisine özel. */
    @GetMapping("/roles")
    public List<StaffRoleDto> roles() {
        return staffRoleService.roles(currentUserService.getCurrentUserId());
    }

    @PostMapping("/roles")
    public StaffRoleDto createRole(@RequestBody StaffRoleRequest r) {
        return staffRoleService.create(currentUserService.getCurrentUserId(), r.name(), r.color(), r.emoji(), r.categories());
    }

    @PutMapping("/roles/{roleId}")
    public StaffRoleDto updateRole(@PathVariable Long roleId, @RequestBody StaffRoleRequest r) {
        return staffRoleService.update(currentUserService.getCurrentUserId(), roleId, r.name(), r.color(), r.emoji(), r.categories());
    }

    @DeleteMapping("/roles/{roleId}")
    public Map<String, String> deleteRole(@PathVariable Long roleId) {
        staffRoleService.delete(currentUserService.getCurrentUserId(), roleId);
        return Map.of("message", "Ekip unvanı silindi.");
    }

    /** Site yöneticisi: ekip üyeleri (admin + site yöneticisi) ve taşıdıkları unvanlar. */
    @GetMapping("/staff")
    public List<StaffDto> staff() {
        return staffRoleService.staffMembers(currentUserService.getCurrentUserId());
    }

    @PutMapping("/staff/{userId}/roles")
    public StaffDto setRoles(@PathVariable Long userId, @RequestBody List<Long> roleIds) {
        return staffRoleService.setUserRoles(currentUserService.getCurrentUserId(), userId, roleIds);
    }

    public record StaffRoleRequest(String name, String color, String emoji, List<SupportCategory> categories) {}
}
