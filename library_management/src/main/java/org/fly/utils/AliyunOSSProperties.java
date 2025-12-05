package org.fly.utils;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "aliyun.oss")// 指定配置文件的前缀
public class AliyunOSSProperties {
    private String endpoint;// 阿里云OSS的网络入口，存的是OSS服务接入地址
    private String bucketName;// 阿里云OSS的仓库名也是存储空间名
    private String region;// 阿里云OSS的地域信息
}
