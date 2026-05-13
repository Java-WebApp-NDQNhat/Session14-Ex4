package com.re.ex4.service;

import com.re.ex4.entity.CartReservation;
import com.re.ex4.entity.Inventory;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.hibernate.Session;
import org.hibernate.Transaction;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.List;

@Service
public class CartInventoryService {
    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private static final String STATUS_RESERVED = "RESERVED";
    private static final String STATUS_COMPLETED = "COMPLETED";
    private static final String STATUS_CANCELLED = "CANCELLED";
    private static final int EXPIRY_MINUTES = 15;

    public void reserveInventory(Long userId, Long productId, int quantity) {
        Transaction tx = null;
        Session session = null;
        try {
            session = entityManager.unwrap(Session.class);
            tx = session.beginTransaction();

            Inventory inventory = session.get(Inventory.class, productId);
            if (inventory == null || inventory.getAvailableStock() < quantity) {
                throw new RuntimeException("Không đủ hàng trong kho hoặc sản phẩm không tồn tại.");
            }

            inventory.setAvailableStock(inventory.getAvailableStock() - quantity);
            session.update(inventory);

            CartReservation reservation = new CartReservation();
            reservation.setUserId(userId);
            reservation.setProductId(productId);
            reservation.setQuantity(quantity);
            reservation.setStatus(STATUS_RESERVED);

            session.save(reservation);

            tx.commit();
        } catch (Exception e) {
            if (tx != null) tx.rollback();
            throw new RuntimeException("Lỗi khi giữ kho: " + e.getMessage(), e);
        }
    }

    public void confirmPayment(Long reservationId) {
        Transaction tx = null;
        Session session = null;
        try {
            session = entityManager.unwrap(Session.class);
            tx = session.beginTransaction();

            CartReservation reservation = session.get(CartReservation.class, reservationId);
            if (reservation == null || !reservation.getStatus().equals(STATUS_RESERVED)) {
                throw new RuntimeException("Đơn hàng không tồn tại hoặc đã được xử lý.");
            }

            reservation.setStatus(STATUS_COMPLETED);
            session.update(reservation);

            tx.commit();
        } catch (Exception e) {
            if (tx != null) tx.rollback();
            throw new RuntimeException("Lỗi khi xác nhận thanh toán: " + e.getMessage(), e);
        }
    }

    @Scheduled(fixedRate = 60000) // Chạy mỗi 60 giây
    public void releaseExpiredInventory() {
        Transaction tx = null;
        Session session = null;
        try {
            session = entityManager.unwrap(Session.class);
            tx = session.beginTransaction();

            LocalDateTime expiryTime = LocalDateTime.now().minusMinutes(EXPIRY_MINUTES);

            String hql = "FROM CartReservation r WHERE r.status = :status AND r.createdAt < :time";
            List<CartReservation> expiredReservations = session.createQuery(hql, CartReservation.class)
                    .setParameter("status", STATUS_RESERVED)
                    .setParameter("time", expiryTime)
                    .list();

            for (CartReservation reservation : expiredReservations) {
                try {
                    Inventory inventory = session.get(Inventory.class, reservation.getProductId());

                    if (inventory != null) {
                        inventory.setAvailableStock(inventory.getAvailableStock() + reservation.getQuantity());
                        session.update(inventory);
                    }

                    reservation.setStatus(STATUS_CANCELLED);
                    session.update(reservation);

                } catch (Exception ex) {
                    System.err.println("Lỗi khi hoàn kho đơn ID " + reservation.getId() + ": " + ex.getMessage());
                }
            }

            tx.commit();
        } catch (Exception e) {
            if (tx != null) tx.rollback();
            System.err.println("Lỗi hệ thống khi chạy tác vụ hoàn kho: " + e.getMessage());
        }
    }

}
