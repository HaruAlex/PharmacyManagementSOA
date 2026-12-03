package controllers;

import play.mvc.*;

/**
 * Bộ điều khiển này xử lý các yêu cầu HTTP
 * gửi đến trang chủ của ứng dụng.
 */
public class HomeController extends Controller {

    /**
     * Hiển thị trang HTML có lời chào.
     * Cấu hình trong tệp <code>routes</code> ánh xạ phương thức này
     * khi ứng dụng nhận yêu cầu <code>GET</code> với đường dẫn <code>/</code>.
     */
    public Result index() {
        return ok(views.html.index.render());
    }

}
