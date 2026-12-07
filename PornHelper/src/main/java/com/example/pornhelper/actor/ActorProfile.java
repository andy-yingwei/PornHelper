package com.example.pornhelper.actor;

/**
 * 描述：演员信息-详细资料
 */
public class ActorProfile {

    private ActorLite actorLite;

    private String gender;

    private String age;

    private String height;

    private String weight;

    private String bust;

    private String hips;

    private String birthday;

    private String birthplace;

    private String nationality;

    private String biography;

    private String tags;

    // ==================== 构造方法 ====================

    public ActorProfile() {}

    public ActorProfile(ActorLite actorLite, String gender, String age, String height, String weight,
                        String bust, String hips, String birthday, String birthplace,
                        String nationality, String biography, String tags) {
        this.actorLite = actorLite;
        this.gender = gender;
        this.age = age;
        this.height = height;
        this.weight = weight;
        this.bust = bust;
        this.hips = hips;
        this.birthday = birthday;
        this.birthplace = birthplace;
        this.nationality = nationality;
        this.biography = biography;
        this.tags = tags;
    }

    // ==================== Getter / Setter ====================

    public ActorLite getActorLite() {
        return actorLite;
    }

    public void setActorLite(ActorLite actorLite) {
        this.actorLite = actorLite;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public String getAge() {
        return age;
    }

    public void setAge(String age) {
        this.age = age;
    }

    public String getHeight() {
        return height;
    }

    public void setHeight(String height) {
        this.height = height;
    }

    public String getWeight() {
        return weight;
    }

    public void setWeight(String weight) {
        this.weight = weight;
    }

    public String getBust() {
        return bust;
    }

    public void setBust(String bust) {
        this.bust = bust;
    }

    public String getHips() {
        return hips;
    }

    public void setHips(String hips) {
        this.hips = hips;
    }

    public String getBirthday() {
        return birthday;
    }

    public void setBirthday(String birthday) {
        this.birthday = birthday;
    }

    public String getBirthplace() {
        return birthplace;
    }

    public void setBirthplace(String birthplace) {
        this.birthplace = birthplace;
    }

    public String getNationality() {
        return nationality;
    }

    public void setNationality(String nationality) {
        this.nationality = nationality;
    }

    public String getBiography() {
        return biography;
    }

    public void setBiography(String biography) {
        this.biography = biography;
    }

    public String getTags() {
        return tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }

    // ==================== 返回类对象数据 ====================

    public String toLogString() {
        return "ActorProfile{" + (actorLite != null ? actorLite.toLogString() : "null")
                + ", gender='" + gender
                + "', age='" + age
                + "', height='" + height
                + "', weight='" + weight
                + "', bust='" + bust
                + "', hips='" + hips
                + "', birthday='" + birthday
                + "', birthplace='" + birthplace
                + "', nationality='" + nationality
                + "', biography='" + biography
                + "', tags='" + tags + "'}";
    }
}