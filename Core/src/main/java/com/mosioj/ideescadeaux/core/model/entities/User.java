package com.mosioj.ideescadeaux.core.model.entities;

import com.google.gson.annotations.Expose;
import com.mosioj.ideescadeaux.core.utils.date.MyDateFormatViewer;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.text.WordUtils;

import java.io.Serializable;
import java.text.MessageFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

public class User implements Comparable<User>, Serializable {

    public static final int NB_DAYS_BEFORE_BIRTHDAY = 5;

    @Expose
    public int id;

    private String password;

    @Expose
    public String email;

    @Expose
    public String name;

    private LocalDate birthday; // utilisé dans MonCompte en jsp - impossible de supprimer le getter pour l'instant
    // FIXME faire le ménage des JSP

    @Expose
    public String avatar;

    private LocalDateTime lastLogin; // utilisé dans l'admin en jsp - impossible de supprimer le getter pour l'instant
    // colonne last_login

    @Expose
    private LocalDateTime creationDate; // utilisé dans l'admin en jsp - impossible de supprimer le getter pour l'instant
    // colonne creation_date

    private LocalDateTime updatedAt;

    public long nbDaysBeforeBirthday; // utilisé dans l'index en jsp - impossible de supprimer le getter pour l'instant

    private Set<UserRole> roles = new HashSet<>();

    public Set<UserParameter> parameters;

    public User(String email, String name, String hashPwd) {
        this.email = email;
        this.name = name;
        this.password = hashPwd;
        this.avatar = "default.png";
        postLoad();
    }

    public User(int id, String name, String email, LocalDate birthday, String avatar) {
        this(id, name, email, avatar);
        this.birthday = birthday;
        postLoad();
    }

    public User(int id, String name, String email, String avatar) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.avatar = avatar;
        postLoad();
    }

    /**
     * Ancien @PostLoad
     */
    private void postLoad() {
        avatar = Optional.ofNullable(avatar).orElse("default.png");
        name = name == null || name.trim().isEmpty() ? email : WordUtils.capitalize(name.trim());
        if (birthday != null) {
            nbDaysBeforeBirthday = getNbDayBeforeBirthday(LocalDate.now(), birthday).orElse(Long.MAX_VALUE);
        }
    }

    public boolean isAdmin() {
        return roles != null && roles.contains(new UserRole(this, UserRole.RoleName.ROLE_ADMIN));
    }

    public boolean matchNameOrEmail(String token) {
        return getName().toLowerCase().contains(token.toLowerCase())
                || email.toLowerCase().contains(token.toLowerCase());
    }

    public static Optional<Long> getNbDayBeforeBirthday(LocalDate now, LocalDate birthday) {
        if (now == null || birthday == null) return Optional.empty();
        LocalDate birthDateAtCurrentYear = birthday.withYear(now.getYear());
        if (birthDateAtCurrentYear.isBefore(now)) {
            birthDateAtCurrentYear = birthDateAtCurrentYear.withYear(now.getYear() + 1);
        }
        return Optional.of(ChronoUnit.DAYS.between(now, birthDateAtCurrentYear));
    }

    public void touchLastLogin() {
        lastLogin = LocalDateTime.now();
    }

    public Optional<LocalDate> getBirthday() {
        return Optional.ofNullable(birthday);
    }

    public void setBirthday(LocalDate birthday) {
        this.birthday = birthday;
        if (birthday != null) {
            this.nbDaysBeforeBirthday = getNbDayBeforeBirthday(LocalDate.now(), birthday).orElse(Long.MAX_VALUE);
        }
    }

    public String getBirthdayAsString() {
        return getBirthday().map(MyDateFormatViewer::formatDayWithYearHidden).orElse("- on ne sait pas...");
    }

    public String getAvatar() {
        return avatar;
    }

    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }

    public String getCreationDate() {
        return MyDateFormatViewer.formatOrElse(creationDate, StringUtils.EMPTY);
    }

    public void setCreationDate(LocalDateTime creationDate) {
        this.creationDate = creationDate;
    }

    public LocalDateTime getCreationDateRaw() {
        return creationDate;
    }

    public String getLastLogin() {
        return MyDateFormatViewer.formatOrElse(lastLogin, StringUtils.EMPTY);
    }

    public LocalDateTime getLastLoginRaw() {
        return lastLogin;
    }

    public void setLastLogin(LocalDateTime lastLogin) {
        this.lastLogin = lastLogin;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public boolean hasSetUpAnAvatar() {
        return StringUtils.isNotBlank(avatar) && !"default.png".equals(avatar);
    }

    public String getAvatarSrcSmall() {
        return MessageFormat.format("small/{0}", getAvatar());
    }

    public String getAvatarSrcLarge() {
        return MessageFormat.format("large/{0}", getAvatar());
    }

    public long getNbDaysBeforeBirthday() {
        return nbDaysBeforeBirthday;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getEmail() {
        return email;
    }

    public String getName() {
        return name == null ? email : name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getLongNameEmail() {
        return MessageFormat.format("{0} ({1})", WordUtils.capitalize(name), email);
    }

    public String getMyDName() {
        String vowel = "aeiuoyéè";
        final boolean hasVowel = vowel.indexOf(Character.toLowerCase(name.charAt(0))) == -1;
        return hasVowel ? MessageFormat.format("de {0}", getName()) : MessageFormat.format("d''{0}", getName());
    }

    public String getPassword() {
        return password;
    }

    public User setPassword(String password) {
        this.password = password;
        return this;
    }

    public Set<UserRole> getRoles() {
        return roles;
    }

    public void setRoles(Set<UserRole> roles) {
        this.roles = roles != null ? roles : new HashSet<>();
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(id);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof User other)) return false;
        return id == other.id;
    }

    @Override
    public String toString() {
        return email;
    }

    @Override
    public int compareTo(User other) {
        return getName().compareToIgnoreCase(other.getName());
    }
}