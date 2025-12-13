package com.aliyun.oss;

import org.springframework.boot.context.properties.ConfigurationProperties;
//注解 作用一：配置文件映射，把.yml的aliyun.oss的对应属性映射到这个类中
//    作用二：把类声明为配置类，让Spring可以扫描到这个类
@ConfigurationProperties(prefix = "aliyun.oss")
public class AliyunOSSProperties {
    private String endpoint;// 阿里云OSS的网络入口，存的是OSS服务接入地址
    private String bucketName;// 阿里云OSS的仓库名也是存储空间名
    private String region;// 阿里云OSS的地域信息

    public String getEndpoint() {
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }

    public String getBucketName() {
        return bucketName;
    }

    public void setBucketName(String bucketName) {
        this.bucketName = bucketName;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    @Override
    public String toString() {
        return "AliyunOSSProperties{" +
                "endpoint='" + endpoint + '\'' +
                ", bucketName='" + bucketName + '\'' +
                ", region='" + region + '\'' +
                '}';
    }
}
