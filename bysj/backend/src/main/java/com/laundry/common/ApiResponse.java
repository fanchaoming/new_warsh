package com.laundry.common;

public class ApiResponse<T> {
    private Integer code;
    private String message;
    private T data;

    @Override
    public String toString() {
        return "ApiResponse{" +
                "code=" + code +
                ", message='" + message + '\'' +
                ", data=" + data +
                '}';
    }

    public ApiResponse() {
    }
//泛型类的方法，一个构造就行了
    public ApiResponse(Integer code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public Integer getCode() {
        return code;
    }
    public void setCode(Integer code) {
        this.code = code;
    }
    public String getMessage() {
        return message;
    }
    public void setMessage(String message) {
        this.message = message;
    }
    public T getData() {
        return data;
    }
    public void setData(T data) {
        this.data = data;
    }
//回想一下python的这种类是怎么写的，先定义一个泛型类，然后定义各种回复类（我喜欢叫他们为过滤类）
//但是回复类不应该写在数据库层也就是dto层吗？
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(200, "success", data);
    }
//`success` 是静态方法，它不能直接使用类的泛型 `T`，因为静态方法属于类本身，而泛型类的 类型参数 是与实例绑定的。
//静态方法需要独立的类型参数，因此必须在方法上声明。
//语法规定：`<T>` 必须写在返回类型 `ApiResponse<T>` 之前，代表“这是一个泛型方法，并引入类型变量 T”。
    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(200, message, data);
    }

    public static <T> ApiResponse<T> fail(String message) {
        return new ApiResponse<>(500, message, null);
    }

    public static <T> ApiResponse<T> unauthorized(String message) {
        return new ApiResponse<>(401, message, null);
    }

    public static <T> ApiResponse<T> forbidden(String message) {
        return new ApiResponse<>(403, message, null);
    }

    public static <T> ApiResponse<T> nihao(String msg){return new ApiResponse<>(500,msg,null);}
}
