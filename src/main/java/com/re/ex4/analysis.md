Phần 1: Phân tích & Đề xuất (Đa giải pháp)
Phân tích I/O: Xác định rõ dữ liệu đầu vào và kết quả mong đợi
Đề xuất tối thiểu 2 giải pháp:
    Giải pháp 1: Sử dụng Database Transaction kết hợp với một trạng thái đơn hàng tạm thời (Pending)
    Giải pháp 2: Sử dụng Hibernate Interceptor hoặc một cơ chế lập lịch (Scheduled Task) để quét và hoàn kho
    (Hoặc các giải pháp về Isolation Levels: Repeatable Read vs. Read Committed)


1. Phân tích I/O

- Đầu vào (Input):
      productId: ID sản phẩm.
      quantity: Số lượng cần giữ.
      userId hoặc sessionId: Định danh người dùng.
      timestamp: Thời gian bắt đầu giữ hàng (để tính 15 phút).

- Đầu ra (Output):
      Trạng thái: "Đã giữ kho thành công" hoặc "Lỗi".
      Cập nhật số lượng thực tế trong bảng Inventory (giảm tạm thời) hoặc bảng Cart (lưu trạng thái Pending).
      Kết quả xử lý hoàn kho: "Đã hoàn kho" hoặc "Lỗi".

2. Đề xuất 2 giải pháp

- Giải pháp 1: Database Transaction + Trạng thái Pending
  + Cơ chế: Khi checkout, tạo một bản ghi đơn hàng với trạng thái PENDING và giảm số lượng trong bảng Inventory ngay lập tức
  + Xử lý hết hạn: Sử dụng cơ chế Optimistic Locking hoặc một bảng Cart_Expiry để lưu thời gian hết hạn
  
- Giải pháp 2: Hibernate Interceptor + Scheduled Task
  + Cơ chế:
    Bước 1 (Checkout): Tạo bản ghi tạm thời trong bảng Cart hoặc Order với trạng thái RESERVED. Giảm số lượng available_stock trong bảng Inventory ngay lập tức nhưng không commit vào trạng thái "Đã bán"
    Bước 2 (Lập lịch): Sử dụng @Scheduled trong Spring để chạy mỗi phút, quét các bản ghi có create_time > 15 phút và status = RESERVED.
    Bước 3 (Hoàn kho): Với mỗi bản ghi hết hạn, thực hiện transaction riêng biệt để tăng lại available_stock và cập nhật trạng thái đơn hàng thành CANCELLED_TIMEOUT


---

Phần 2: So sánh và Lựa chọn
Lập bảng so sánh: So sánh 2 giải pháp trên các tiêu chí: Tốc độ xử lý, Độ an toàn dữ liệu, Tài nguyên bộ nhớ, và Độ phức tạp khi bảo trì code
Chốt lựa chọn: Chọn 1 giải pháp phù hợp nhất với bối cảnh thương mại điện tử có lượng truy cập cao


Tốc độ xử lý: 
- 1 Nhanh ở bước checkout, nhưng có thể chậm khi đồng bộ nếu dùng lock nặng
- 2 Rất nhanh ở checkout. Tốc độ hoàn kho phụ thuộc vào tần suất quét (có độ trễ nhỏ)

Độ an toàn dữ liệu
- 1 Trung bình. Dễ xảy ra Deadlock nếu nhiều người cùng lúc checkout và hủy.
- 2 Cao. Tách biệt transaction giữ kho và hoàn kho, tránh Deadlock.

Tài nguyên bộ nhớ
- 1: Thấp.
- 2: Trung bình (cần bộ nhớ để chạy tác vụ định kỳ)

Độ phức tạp bảo trì
- 1: Thấp.
- 2: Trung bình (cần quản lý logic quét và xử lý ngoại lệ)

Phù hợp hệ thống cao
- 1: Không tối ưu do nguy cơ Deadlock cao
- 2: Rất phù hợp, giải quyết triệt để vấn đề "Long-running transaction"


