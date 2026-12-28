package cn.zhixu;

class BusinessException extends RuntimeException {
    private final int status;

    BusinessException(int status, String message) {
        super(message);
        this.status = status;
    }

    int status() { return status; }
}
