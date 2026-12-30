package com.printcraft.printcraft_backend.auth.service;

import com.printcraft.printcraft_backend.GlobalExceptionHandler.UserAlreadyExistsException;
import com.printcraft.printcraft_backend.Security.JwtUtil;
import com.printcraft.printcraft_backend.auth.dto.OtpRequest;
import com.printcraft.printcraft_backend.auth.dto.RegisterRequest;
import com.printcraft.printcraft_backend.auth.dto.RegisterResponse;
import com.printcraft.printcraft_backend.auth.dto.VerifyOtpRequest;
import com.printcraft.printcraft_backend.user.domain.Role;
import com.printcraft.printcraft_backend.user.domain.User;
import com.printcraft.printcraft_backend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {
    private final UserRepository userRepository;
    private final JwtUtil jwtUtil;
    //importing SMS_API_KEY(MSG91 -- SMS)
    @Value("${msg91.api.key}")
    private String msg91AuthKey;
    @Value("${msg91.template.id}")
    private String msg91TemplateId;
    private final RedisTemplate<String, String> redisTemplate;
//   SMS MSG91 FUNCTIONALLITY->
private static final SecureRandom RANDOM = new SecureRandom();
    private static final String MSG91_FLOW_URL = "https://control.msg91.com/api/v5/flow";
    //Per day max 500
    private static final int DAILY_OTP_CAP = 500;   // max OTP SMS for the whole site per day
    private final RestTemplate msg91Http = buildHttp();

    private static RestTemplate buildHttp() {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(5_000);   // max 5 second to connect
        f.setReadTimeout(10_000);     // max 10 second to wait for the reply -- prevent multiple req at one time
        return new RestTemplate(f);
    }

    @SuppressWarnings("unchecked")
    private boolean sendSmsViaMsg91(String phoneNo, String otp) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("authkey", msg91AuthKey);

            Map<String, Object> body = Map.of(
                    "template_id", msg91TemplateId,
                    "short_url", "0",
                    "recipients", List.of(Map.of("mobiles", "91" + phoneNo, "OTP", otp)));

            Map<String, Object> res = msg91Http.postForObject(
                    MSG91_FLOW_URL, new HttpEntity<>(body, headers), Map.class);

            boolean ok = res != null && "success".equals(res.get("type"));
            //logged for issue check
            log.info("MSG91 response for {}: {}", mask(phoneNo), res);
            if (!ok) log.warn("MSG91 rejected OTP for {}: {}", mask(phoneNo), res);
            return ok;
        } catch (Exception e) {
            log.error("MSG91 call failed for {}: {}", mask(phoneNo), e.getMessage());
            return false;
        }
    }

    private static String mask(String phone) {
        return (phone == null || phone.length() < 4) ? "****" : "******" + phone.substring(phone.length() - 4);
    }
//    Transactions:->  @Transactional ensures save() rollback if something fails after the duplicate checks.
    @Transactional
    public RegisterResponse register(RegisterRequest request){
        //logging
        log.info("Registration attempt for phone: {}", mask(request.getPhoneno()));
        //FIRST CHECK IF THERE HAS ANY USER LOGGEDIN OR NOT
        Optional<User> existingUser = userRepository.findByphoneNo(request.getPhoneno());
        User user;
        if(existingUser.isPresent()){
            // user already exists → just return success (login case)
            user=existingUser.get();
            log.info("User already exists: {}", user.getId());

            return RegisterResponse.builder()
                    .phoneNo(user.getPhoneNo())
                    .message("User already exists, proceed to OTP verification")
                    .timestamp(LocalDateTime.now())
                    .build();
        }else {
            if(request.getEmail() != null && userRepository.existsByEmail(request.getEmail())){
                throw new RuntimeException("Email already in use");
            }
        }
        user = User.builder()
                .name(request.getName())
                .phoneNo(request.getPhoneno())
                .email(request.getEmail())
                .role(Role.USER)  //hardcoded to avoid anyone's trapping !!!
                .build();
       User savedUser =  userRepository.save(user);
       //logging
        log.info("New User registered successfully: {}", savedUser.getId());
        return RegisterResponse.builder()
                .phoneNo(request.getPhoneno())
                .message("User registered successfully,proceed to OTP verification")
                .timestamp(LocalDateTime.now())
                .build();
    }
//SO NOW SYSTEM BEHAVES LIKE-> Case	               Behavior
//                             New user   -->>	   Create user
//                             Existing user --->>   Treat as login
//                             Both  --->>	       Go to OTP

    //OTP Functions:->
    public String sendOTP(OtpRequest otpRequest){
        String generic = "If the account exists, an OTP has been sent";
        //first need all checks
        String coolDownKey = "OTP_COOLDOWN:"+otpRequest.getPhoneno();
        //cooldown to give me the server rest [stop-over clicking]
        Boolean saved = redisTemplate.opsForValue()
                .setIfAbsent(coolDownKey, "1", 45, TimeUnit.SECONDS);
        if (!Boolean.TRUE.equals(saved)) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,   // 429
                    "Please wait before requesting another OTP");
        }
//        Rate limit: 8 requests per 10 minutes
        String attemptsKey = "OTP_ATTEMPTS:"+otpRequest.getPhoneno();
        Long attempts = redisTemplate.opsForValue().increment(attemptsKey);
        //10-minutes key-window... after 10mins again it expires
        if(Long.valueOf(1).equals((attempts))){
            redisTemplate.expire(attemptsKey, 10, TimeUnit.MINUTES);
        }
        //only 8 requests
        if(attempts==null || attempts>8){
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Too many OTP requests. Try later.");
        }
        //first check the phone no. existence, if not means //unknown+un-registered
        if(!userRepository.existsByphoneNo(otpRequest.getPhoneno())){
            // free the cooldown so the user can register and request an OTP straight away
            redisTemplate.delete(coolDownKey);
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No account found for this number");
        }
        //checking otp capacity ((*later will add IP-Striction,captcha)
        // Global cost guard: counts every OTP SMS the site sends today
        String dayKey = "OTP_DAILY:" + LocalDate.now();
        if (bump(dayKey, 26, TimeUnit.HOURS) > DAILY_OTP_CAP) {
            log.error("Daily OTP cap ({}) reached. Possible abuse, check the wallet.", DAILY_OTP_CAP);
            redisTemplate.delete(coolDownKey);                    // don't punish the user with a 45 s wait
            redisTemplate.opsForValue().decrement(attemptsKey);   // this request is not counted against the number
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "OTP service is busy. Try again later.");
        }
        //generate otp
      String otp = String.format("%06d",RANDOM.nextInt(1_000_000));
      //store in redis for 5 mins AND 100 requests → system crash --->>RATE LIMIT APPLYING
        String key = "OTP:" + otpRequest.getPhoneno();
        redisTemplate.opsForValue().set(key,otp,5, TimeUnit.MINUTES); //5MINS EXPIRY
        //Each otp got 5 total check period.if wrong for 5 times--reject--request new OTP
        redisTemplate.delete("OTP_VERIFY_ATTEMPTS:" + otpRequest.getPhoneno()); // new OTP, new count
        //logging in console
//        log.info("OTP for {} is {}", otpRequest.getPhoneno(), otp);
        boolean sent = sendSmsViaMsg91(otpRequest.getPhoneno(), otp);
        if(!sent){
            // MSG91 failed, so the user never received this OTP. Undo everything
            // we did earlier in this request so the user is not punished:
            redisTemplate.delete(key);                           // remove the OTP that was never delivered
            redisTemplate.delete(coolDownKey);                   // allow an immediate retry (no 45 s wait)
            redisTemplate.opsForValue().decrement(attemptsKey);  // don't count the failed send in the limit
            redisTemplate.opsForValue().decrement(dayKey);   // failed SMS doesn't count
            // 502 = our SMS provider failed. It is not the user's mistake.
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Could not send OTP. Please try again.");
        }

        // Add this right after generating the secure OTP string
//        log.info("🔥 [DEMO ACTIVE] Generated OTP for Phone {} is: {}", otpRequest.getPhoneno(), otp);

        return generic;
    }

  //method for checking limit:
  private long bump(String key, long window, TimeUnit unit) {
      Long n = redisTemplate.opsForValue().increment(key);
      //null pointer xception handled
      if(n==null){
          return Long.MAX_VALUE;
      }
      if (n == 1) {
          redisTemplate.expire(key, window, unit);
      }
      return n;
  }
    //verifying OTP Function :->
    public String verifyOTP(VerifyOtpRequest request) {

        String key = "OTP:" + request.getPhoneno();
        String storedOtp = redisTemplate.opsForValue().get(key);

        if (storedOtp == null) {
            throw new RuntimeException("OTP expired or not found");
        }
     //starting verifying by checking request.getPHONE()
        String verifyKey = "OTP_VERIFY_ATTEMPTS:" + request.getPhoneno();
        //now Prevention of OTP-Misuse -count
        long tries = bump(verifyKey,5,TimeUnit.MINUTES);
        //limit check
        if(tries>5){
            //first delete key from redis before requesting a new  key
            redisTemplate.delete(key); // otp now invalid
            throw new RuntimeException("Too many wrong attempts. Request a new OTP.");
        }
        //then compare usergivenOTP === Stored otp in redis
        if(!storedOtp.equals(request.getOtp())){
            throw new RuntimeException("Invalid OTP");
        }

        // ✅ OTP correct → delete
        redisTemplate.delete(key);
        redisTemplate.delete(verifyKey);

        // ✅ get user
        User user = userRepository.findByphoneNo(request.getPhoneno())
                .orElseThrow(() -> new RuntimeException("User not found"));

        // ✅ generate JWT
        return jwtUtil.generateToken(
                user.getPhoneNo(),
                user.getRole().name(),
                user.getName()
        );
    }
}
