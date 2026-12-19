package com.mosioj.ideescadeaux.core.model.entities.text;

import com.google.gson.annotations.Expose;
import com.mosioj.ideescadeaux.core.model.entities.*;
import com.mosioj.ideescadeaux.core.utils.date.MyDateFormatViewer;

import java.text.MessageFormat;
import java.time.LocalDateTime;
import java.util.*;

public class Idee extends EntityWithText {

    @Expose
    public int id;

    @Expose
    public User owner;

    @Expose
    public Categorie categorie;

    @Expose
    public Priority priority;

    @Expose
    public User surpriseBy;

    @Expose
    public String image;

    /**
     * La date de modification dans un format lisible.
     */
    private LocalDateTime lastModified;

    public User createdBy;

    public LocalDateTime createdOn;

    private String status;

    public Set<Question> questions;
    public Set<Comment> comments;
    public Set<IsUpToDate> upToDateRequest;
    public Set<SousReservation> partialBooking;

    public Idee(User bookedBy, IdeaGroup group, String isSubBooked, LocalDateTime bookedOn) {
        // FIXME : référencer directement la sous réservation -- le mettre dans la nouvelle table booking info
        // => pour isSubBooked
        this.bookingInformation = BookingInformation.fromAllPossibilities(bookedBy, group, isSubBooked, bookedOn);
    }

    public Idee(BookingInformation bookingInformation) {
        this.bookingInformation = bookingInformation;
    }

    // ===========================
    // +++++++++++++++++++++++++++
    // Other fields, non DB stored
    // +++++++++++++++++++++++++++
    // ===========================

    /**
     * La date de modification dans un format lisible.
     */
    @Expose
    private String modificationDate;

    @Expose
    public BookingInformation bookingInformation;

    @Expose
    public boolean hasBeenDeleted;

    /** Miroir de la colonne IDEES.reserve_le (pas stocké dans BookingInformation). */
    private LocalDateTime bookedOn;

    public LocalDateTime getBookedOn() {
        return bookedOn;
    }

    public void setBookedOn(LocalDateTime bookedOn) {
        this.bookedOn = bookedOn;
    }

    public void setLastModified(LocalDateTime lastModified) {
        this.lastModified = lastModified;
        this.modificationDate = MyDateFormatViewer.formatOrElse(lastModified, "-- on ne sait pas --");
    }

    public LocalDateTime getLastModified() {
        return lastModified;
    }

    public void setStatus(String status) {
        this.status = status;
        this.hasBeenDeleted = "DELETED".equals(status);
    }

    public String getStatus() {
        return status;
    }

    /**
     * Mask booking information when providing the idea of the connected user.
     */
    public void maskBookingInformation() {
        bookingInformation = null;
    }

    // ===========================
    // +++++++++++++++++++++++++++
    // Other fields, non DB stored
    // +++++++++++++++++++++++++++
    // ===========================

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Idee idee = (Idee) o;
        return id == idee.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.valueOf(id);
    }

    // Getters

    /**
     * @return True if this idea has been deleted.
     */
    public boolean isDeleted() {
        return hasBeenDeleted;
    }

    /**
     * @return The booking type - or NONE if no booking so far.
     */
    public BookingInformation.BookingType getBookingType() {
        return getBookingInformation().map(BookingInformation::getBookingType)
                .orElse(BookingInformation.BookingType.NONE);
    }

    /**
     * @return The owner of the surprise if it exists
     */
    public Optional<User> getSurpriseBy() {
        return Optional.ofNullable(surpriseBy);
    }

    /**
     * @return True if and only if this is a surprise.
     */
    public boolean isASurprise() {
        return getSurpriseBy().isPresent();
    }

    /**
     * @return All people that have booked this idea. Can be by direct booking, by a group, or by a partial booking.
     */
    public List<User> getBookers() {
        return getBookingInformation().map(bi -> bi.getBookers(this)).orElse(Collections.emptyList());
    }

    /**
     * @return The priority of this idea.
     */
    public Priority getPriority() {
        return priority;
    }

    /**
     * @return The idea identifier.
     */
    public int getId() {
        return id;
    }

    /**
     * @param maxLength Maximum number of character for the summary.
     * @return The idea text, with a maximum of maxLength characters.
     */
    public String getTextSummary(int maxLength) {

        String initial = getText();
        if (initial.length() > maxLength) {
            StringBuilder sb = new StringBuilder();
            boolean needSemiColon = false;
            for (int i = 0; i < maxLength - 3; i++) {
                char c = initial.charAt(i);
                sb.append(c);
                if (needSemiColon && c == ';') {
                    needSemiColon = false;
                }
                if (c == '&') {
                    needSemiColon = true;
                }
            }
            int i = maxLength - 3;
            while (needSemiColon && i != initial.length()) {
                char c = initial.charAt(i);
                sb.append(c);
                i++;
                if (c == ';') {
                    break;
                }
            }
            sb.append("...");
            return sb.toString();
        }

        return initial;
    }

    public String getImage() {
        return image;
    }

    public String getImageSrcSmall() {
        return MessageFormat.format("small/{0}", image);
    }

    public Categorie getCategory() {
        return categorie;
    }

    /**
     * @return The person's idea.
     */
    public User getOwner() {
        return owner;
    }

    /**
     * @return The booking information of this idea.
     */
    public Optional<BookingInformation> getBookingInformation() {
        return Optional.ofNullable(bookingInformation);
    }

    /**
     * @return The question list on this idea, if any.
     */
    public Set<Question> getQuestions() {
        return questions;
    }

    /**
     * @return The comment list on this idea, if any.
     */
    public Set<Comment> getComments() {
        return comments;
    }

    /**
     * @return The up to date requests, if any.
     */
    public Set<IsUpToDate> getUpToDateRequest() {
        return upToDateRequest;
    }

    /**
     * @return The builder.
     */
    public static IdeaBuilder builder() {
        return new IdeaBuilder();
    }

    /**
     * Idea builder.
     */
    public static final class IdeaBuilder {

        // Idea constructor fields
        private int id;
        private User owner;
        private String text;
        private Categorie categorie;
        private String image;
        private Priority priority;
        private LocalDateTime lastModified;
        private User surpriseBy;
        private BookingInformation bookingInformation;
        private User createdBy;

        /**
         * @param id The identifier of this idea.
         * @return The idea build.
         */
        public IdeaBuilder withId(int id) {
            this.id = id;
            return this;
        }

        /**
         * @param owner The owner of this idea.
         * @return The idea build.
         */
        public IdeaBuilder withOwner(User owner) {
            this.owner = owner;
            return this;
        }

        /**
         * @param text The text of this idea.
         * @return The idea build.
         */
        public IdeaBuilder withText(String text) {
            this.text = text;
            return this;
        }

        /**
         * @param categorie The categorie of this idea.
         */
        public IdeaBuilder withCategory(Categorie categorie) {
            this.categorie = categorie;
            return this;
        }

        /**
         * @param image The picture of this idea.
         * @return The idea build.
         */
        public IdeaBuilder withPicture(String image) {
            this.image = image;
            return this;
        }

        /**
         * @param priority The priority of this idea.
         */
        public IdeaBuilder withPriority(Priority priority) {
            this.priority = priority;
            return this;
        }

        /**
         * @param lastModified The timestamp of the last modification of this idea.
         * @return The idea build.
         */
        public IdeaBuilder withLastModificationDate(LocalDateTime lastModified) {
            this.lastModified = lastModified;
            return this;
        }

        /**
         * @param surpriseBy The user that created this surprise.
         * @return The idea build.
         */
        public IdeaBuilder withSurpriseOwner(User surpriseBy) {
            this.surpriseBy = surpriseBy;
            return this;
        }

        /**
         * @param bookingInformation The booking information of this idea.
         * @return The idea build.
         */
        public IdeaBuilder withBookingInformation(BookingInformation bookingInformation) {
            this.bookingInformation = bookingInformation;
            return this;
        }

        /**
         * @param createdBy The user that created this idea.
         * @return The idea build.
         */
        public IdeaBuilder withCreatedBy(User createdBy) {
            this.createdBy = createdBy;
            return this;
        }

        /**
         * @return Builds the idea with the given parameters.
         */
        public Idee build() {
            Idee idee = new Idee(bookingInformation);
            idee.id = id;
            idee.owner = owner;
            idee.setText(text);
            idee.categorie = categorie;
            idee.image = image;
            idee.priority = priority;
            idee.lastModified = lastModified;
            idee.surpriseBy = surpriseBy;
            idee.createdBy = createdBy;
            return idee;
        }

    }
}
