package dev.vaibhavjain.salondesk.customer;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Manages salon customers and online-booking block status (FR8, FR15). */
@Service
public class CustomerService {

    private final CustomerRepository customers;

    public CustomerService(CustomerRepository customers) {
        this.customers = customers;
    }

    /** Finds an existing customer by salon + phone (keeping the stored name) or creates a new one. */
    @Transactional
    public Customer findOrCreate(UUID salonId, String phone, String name) {
        return customers.findBySalonIdAndPhone(salonId, phone)
                .orElseGet(() -> customers.save(Customer.create(salonId, phone, name.trim())));
    }

    @Transactional(readOnly = true)
    public boolean isBlocked(UUID salonId, String phone) {
        return customers.findBySalonIdAndPhone(salonId, phone)
                .map(Customer::isBlocked)
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public Optional<UUID> findId(UUID salonId, String phone) {
        return customers.findBySalonIdAndPhone(salonId, phone).map(Customer::getId);
    }
}
