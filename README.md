## Hướng dẫn sử dụng Template Java XDP Project cho Service

Một ứng dụng hoàn chỉnh sẽ bao gồm 2 phần, Frontend và Backend.

Một project Frontend được hiểu là đại diện cho một Application

Một project Backend được hiểu là đại diện cho một Service

Đây là template mẫu cho một project **Backend**. Phục vụ mục đích để lập trình viên có thể nhanh chóng khởi tạo dự án và phát triển trên framework XDP

Sau khi tạo mới một dự án trắng, sẽ copy toàn bộ source code từ dự án template này vào và thực hiện một số thao tác như sau:

***Replace toàn bộ project theo keyword***

![](https://gitlab.xdp.vn/xdp/xdp-template/template-service/-/raw/main/guide/_replace.png)

> - erp-accounting => Tên namespace trên Rancher được cấp bởi DevOps, ví dụ (erp)
> - erp-accounting-service-v2 => tên service (lưu ý sẽ phải trùng với app_name khi build ra image trên gitlab-ci pattern tên là *module-app-service* )
> - Quản lý kế toán => mô tả (ui for erp)
> - erp-accounting => Topic đặt lịch trên hệ thống core (có thể không sử dụng)
> - "1.0.0" => version lựa chọn mặc định khi bật ứng dụng (ví dụ: "1.0.0", "qas-1.0.0", "prod-1.0.0" ...)
> - ["1.0.0", "1.0.1", "1.0.2"] => danh sách version hiện hữu trên registry (ví dụ: ["1.0.0", "1.0.1", "1.0.2"] ...)
> - erp_accounting_service_v2 => Schema của database (đặt theo chuẩn ###_###)
> - 172.16.101.39 => IP Host của database
> - 5432 => Port của database
> - xdp => Username trên database
> - gjEyCJRruMz28kw96OWXy5JBN9pOROXT => Password trên database
> - 172.16.101.36 => IP Host của Redis
> - 6379 => Port của Redis
> - 172.16.101.36:9092 => Đường dẫn của Kafka
> - 172.16.101.36:2181 => Đường dẫn của Zookeeper

```
	LƯU Ý KHÔNG SỬA:
	Sử dụng file application trong project heml3, KHÔNG SỬA một số keyword
		- DB_HOST
		- DB_URL
		- DB_USERNAME
		- DB_PASSWORD
		- KAFKA_URL
		- REDIS_CONFIG
		- REDIS_HOST
		- REDIS_PORT
		- REDIS_URL
		- API_KEY
		- ANSI_STATUS
		- ROUTE_CONTEXT
		- DATE_FORMAT
		- TZ
```
## Deploy ứng dụng lên môi trường Rancher
Devlead sau khi nhận bàn giao Project và Namepsace trên Rancher thì vào khu vực được phân quyền và tạo Catalog trỏ về Project dự án của mình
( <em>Ví dụ trong trường hợp này là namespace: ebidding và service của mình là ebidding-bsr-service</em> )
### Tạo Catalog

### Chọn namespace đã được phân quyền
![](https://gitlab.xdp.vn/xdp/xdp-template/template-service/-/raw/main/guide/_choice_namespace.png)

### Tạo catalog từ source code dự án (lưu ý chọn đúng nhánh source code)
![](https://gitlab.xdp.vn/xdp/xdp-template/template-service/-/raw/main/guide/_add_catalog.png)
![](https://gitlab.xdp.vn/xdp/xdp-template/template-service/-/raw/main/guide/_add_catalog_detail.png)

### Chọn Catalog vừa được thêm mới
![](https://gitlab.xdp.vn/xdp/xdp-template/template-service/-/raw/main/guide/_launch.png)
![](https://gitlab.xdp.vn/xdp/xdp-template/template-service/-/raw/main/guide/_choice_launch.png)

### Kiểm tra một số cấu hình cần thiết
![](https://gitlab.xdp.vn/xdp/xdp-template/template-service/-/raw/main/guide/_choice_launch_2.png)
![](https://gitlab.xdp.vn/xdp/xdp-template/template-service/-/raw/main/guide/_choice_launch_3.png)

### Ứng dụng đã chạy thành công
![](https://gitlab.xdp.vn/xdp/xdp-template/template-service/-/raw/main/guide/_done.png)