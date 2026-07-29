package com.glaps12.ecommerce.controller;

import com.glaps12.ecommerce.dao.AddressRepository;
import com.glaps12.ecommerce.dto.AddressDto;
import com.glaps12.ecommerce.entity.Address;
import com.glaps12.ecommerce.entity.User;
import com.glaps12.ecommerce.service.CurrentUserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/addresses")
public class AddressController {

    private final AddressRepository addressRepository;
    private final CurrentUserService currentUserService;

    public AddressController(AddressRepository addressRepository, CurrentUserService currentUserService) {
        this.addressRepository = addressRepository;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public ResponseEntity<?> getAddresses(Authentication authentication) {
        User user = currentUserService.requireUser(authentication);
        List<AddressDto> addresses = addressRepository
                .findByUserIdOrderByDateCreatedDesc(user.getId())
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());

        return ResponseEntity.ok(addresses);
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> createAddress(
            Authentication authentication,
            @Valid @RequestBody AddressDto dto) {
        User user = currentUserService.requireUser(authentication);
        Address address = new Address();
        address.setUser(user);
        mapDtoToEntity(dto, address);
        addressRepository.save(address);

        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(address));
    }

    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<?> updateAddress(
            @PathVariable Long id,
            Authentication authentication,
            @Valid @RequestBody AddressDto dto) {
        User user = currentUserService.requireUser(authentication);
        Optional<Address> optionalAddress = addressRepository.findByIdAndUserId(id, user.getId());
        if (optionalAddress.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("success", false, "message", "Address not found."));
        }

        Address address = optionalAddress.get();
        mapDtoToEntity(dto, address);
        addressRepository.save(address);

        return ResponseEntity.ok(toDto(address));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<?> deleteAddress(@PathVariable Long id, Authentication authentication) {
        User user = currentUserService.requireUser(authentication);
        Optional<Address> optionalAddress = addressRepository.findByIdAndUserId(id, user.getId());
        if (optionalAddress.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("success", false, "message", "Address not found."));
        }

        addressRepository.delete(optionalAddress.get());
        return ResponseEntity.ok(Map.of("success", true, "message", "Address deleted."));
    }

    private void mapDtoToEntity(AddressDto dto, Address address) {
        address.setLabel(dto.getLabel());
        address.setFullName(dto.getFullName());
        address.setPhoneNumber(dto.getPhoneNumber());
        address.setCity(dto.getCity());
        address.setDistrict(dto.getDistrict());
        address.setNeighborhood(dto.getNeighborhood());
        address.setStreet(dto.getStreet());
        address.setBuildingNo(dto.getBuildingNo());
        address.setApartmentNo(dto.getApartmentNo());
        address.setPostalCode(dto.getPostalCode());
        
        String full = String.format("%s %s No: %s D: %s", 
                address.getNeighborhood() != null ? address.getNeighborhood() : "", 
                address.getStreet() != null ? address.getStreet() : "", 
                address.getBuildingNo() != null ? address.getBuildingNo() : "", 
                address.getApartmentNo() != null ? address.getApartmentNo() : "").trim();
        address.setFullAddress(full.isEmpty() ? null : full);
    }

    private AddressDto toDto(Address address) {
        return new AddressDto(
                address.getId(),
                address.getLabel(),
                address.getFullName(),
                address.getPhoneNumber(),
                address.getCity(),
                address.getDistrict(),
                address.getNeighborhood(),
                address.getStreet(),
                address.getBuildingNo(),
                address.getApartmentNo(),
                address.getPostalCode(),
                address.getFullAddress()
        );
    }
}
