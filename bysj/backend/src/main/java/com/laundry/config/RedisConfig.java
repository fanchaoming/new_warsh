package com.laundry.config;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;

/**
 * Redis 配置
 *
 * 核心要解决的问题：序列化方式。
 * Redis 里只能存"字节"，Java 对象进 Redis 前必须变成字节（序列化），
 * 读出来时再变回 Java 对象（反序列化）。
 *
 * Spring 默认的序列化是 JDK 序列化（二进制乱码），
 * 存进去长这样：\xAC\xED\x00\x05t\x00\x04name...
 * 在 redis-cli 里看不出来内容，别的语言（Python/PHP）也读不了。
 * 所以我们要改成：key 用 String，value 用 JSON，人可读、跨语言通用。
 */
//序列化器 = 翻译官：Java 对象（内存里）和字节（Redis 里）互相翻译。
//      对象 → 序列化器 → 字节（存进 Redis）
//      字节 → 序列化器 → 对象（读出来）


@Configuration
@EnableCaching // 开启 Spring 缓存注解支持（@Cacheable / @CacheEvict 等）
public class RedisConfig {

    /**
     * RedisTemplate：手动操作 Redis 时用（后面的统计接口实战会用到）
     */
    @Bean//第二步：用这个翻译官（即第一步返回的那个序列化器）武装你的 RedisTemplate
    public org.springframework.data.redis.core.RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {
        org.springframework.data.redis.core.RedisTemplate<String, Object> template = new org.springframework.data.redis.core.RedisTemplate<>();
        template.setConnectionFactory(factory);//告诉 template：你连哪个 Redis。没有这行它不知道去哪连。
        // key 一律用 String 序列化：保证 redis-cli 里能看到 readable 的 key（如 services::all）
        StringRedisSerializer keySerializer = new StringRedisSerializer();
        // value 用 JSON 序列化（复用下面配置好的那个，含 LocalDateTime 支持）
        GenericJackson2JsonRedisSerializer valueSerializer = jsonSerializer();//调用jsonSerializer()函数返回序列化器
        // 所有 key（普通 key 和 Hash 的 field）都用 String 序列化
        template.setKeySerializer(keySerializer);//普通 key（如 services::all）
        template.setHashKeySerializer(keySerializer);//普通 value,JSON
        // 所有 value（普通 value 和 Hash 的 value）都用 JSON 序列化
        template.setValueSerializer(valueSerializer);//Hash 结构的 field 名,String
        template.setHashValueSerializer(valueSerializer);//Hash 结构的 value,JSON
        template.afterPropertiesSet();// 初始化，必须调
        return template;
    }

    /**
     * 造一个支持 Java 8 时间类型（LocalDateTime 等）的 JSON 序列化器。
     * 坑：GenericJackson2JsonRedisSerializer 默认自带的 ObjectMapper 不认识 LocalDateTime，
     * 序列化公告（有 publishTime/createTime 字段）会直接抛异常。所以必须手动注册 JavaTimeModule。
     */
    @Bean//第一步：造一个“会 JSON 翻译的序列化器”。
    public GenericJackson2JsonRedisSerializer jsonSerializer() {//最核心的一个 Bean
        ObjectMapper om = new ObjectMapper();
        om.setVisibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.ANY);
        // ① 认识 Java 8 时间类型
        om.registerModule(new JavaTimeModule());
        // ② 时间不要存成毫秒数（默认），要存成可读字符串："2026-08-12T14:30:00"
        om.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        // ③ 存类型信息（@class 字段），这样反序列化时才能还原成 List<LaundryService> 而不是 LinkedHashMap
        om.activateDefaultTyping(LaissezFaireSubTypeValidator.instance,
                ObjectMapper.DefaultTyping.NON_FINAL, JsonTypeInfo.As.PROPERTY);
        return new GenericJackson2JsonRedisSerializer(om);
    }

    /**
     * 缓存管理器：@Cacheable 注解背后的执行者。
     * 决定：缓存多久过期、key 长什么样、value 用什么序列化。
     */
    @Bean//第三步：让@Cacheable也按同样的规矩办事
    public CacheManager cacheManager(RedisConnectionFactory factory) {
        RedisCacheConfiguration config = RedisCacheConfiguration.defaultCacheConfig()
                // 默认过期时间 30 分钟。业务上可以按 cacheNames 单独覆盖（后面讲）
                .entryTtl(Duration.ofMinutes(30))
                // key 序列化：String（和 RedisTemplate 保持一致）
                .serializeKeysWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new StringRedisSerializer()))
                // value 序列化：JSON（和 RedisTemplate 保持一致）
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(jsonSerializer()));
        return RedisCacheManager.builder(factory)
                .cacheDefaults(config)
                .build();
    }
}
//精讲

//Redis 只认识字节，所以你需要把 User 对象翻译成一串字节存进去；读出来时，再翻译回 Use。这个翻译官就是序列化器（Serializer）
//Spring 给了你两个重要工具：
//RedisTemplate：你手动调用 redisTemplate.opsForValue().set("user:1", user) 时，它需要序列化器。
//CacheManager：你用 @Cacheable 时，Spring 自动帮你读写缓存，它也需要序列化器。
//为什么要自定义序列化器？默认的不好吗？
//Spring 提供的默认序列化器是 JdkSerializationRedisSerializer。
//它会把你的对象序列化成 Java 特有的二进制格式，存进 Redis 后长这样：\xAC\xED\x00\x05t\x00\x04name...


//所以我们要统一规则：Key 用纯字符串，Value 用 JSON，这样人眼可读，跨语言通用。这就是该Java类里做所有事情的总目标。

// 第一步：造一个“会 JSON 翻译的序列化器”
//你需要一个序列化器，能把 User 对象变成 JSON 字节流，也能把 JSON 字节流变回 User。

//Spring Data Redis内置了GenericJackson2JsonRedisSerializer，
//它底层用 Jackson 的 ObjectMapper。但它的默认 ObjectMapper 有坑：
//1、不认识 LocalDateTime，一序列化就炸。
//2、默认序列化后不保留类型信息，反序列化回来会变成 LinkedHashMap，而不是你的 User 类
//意思就是内置了一个序列化器GenericJackson2JsonRedisSerializer（在上面导入了），这个序列化器的底层需要一个ObjectMapper，
//但是它默认的ObjectMapper有1、2、两个坑，所以需要自己造一个 ObjectMapper，塞给这个序列化器。
//这就是上面代码里 jsonSerializer() 方法做的事。
//
//第二步：用这个翻译官武装你的 RedisTemplate
//RedisTemplate 需要知道：传进来的 Key 怎么翻译成字节，Value 怎么翻译成字节。
//把刚刚的JSON翻译官作为value的序列化器，Key则用一个最简单的StringRedisSerializer，保证key是纯字符串。

//第二步写完后，手动操作Redis已经没问题了。
//比如：
//redisTemplate.opsForValue().set("user:1", user);
//存进 Redis 后，在 redis-cli 里 GET user:1 会看到：
//{
//  "@class": "com.xxx.User",
//  "name": "Alice",
//  "age": 30,
//  "birthday": "2026-08-12T10:00:00"
//}
//完美。

//第三步：让@Cacheable也按同样的规矩办事
//@Cacheable是由CacheManager驱动的，它有自己的序列化配置，
// 不会用你上面配好的RedisTemplate。所以你必须在CacheManager里把同样的序列化规则再说一遍。
//此外，@Cacheable 通常需要设置过期时间，否则缓存永远不清，内存会爆。
//所以你要建一个 CacheManager 的 Bean
//不写的话，@Cacheable 会用 JDK 序列化，白费了刚才的 JSON 配置。
//过期时间不设，数据永远不过期，Redis 内存撑满后直接写不进新数据。


//最后
//别忘了开关：@EnableCaching
//这个注解告诉 Spring：“我要用缓存注解了，帮我自动创建代理”。
//写在任意一个配置类上即可：
//@Configuration
//@EnableCaching
//public class RedisConfig { ... }