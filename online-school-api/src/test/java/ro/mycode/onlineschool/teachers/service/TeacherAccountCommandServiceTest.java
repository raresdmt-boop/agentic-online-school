package ro.mycode.onlineschool.teachers.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.mycode.onlineschool.teachers.TeacherFixtures;
import ro.mycode.onlineschool.teachers.model.Teacher;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;
import ro.mycode.onlineschool.users.model.CurrentUser;

@ExtendWith(MockitoExtension.class)
class TeacherAccountCommandServiceTest {

    private static final CurrentUser ANA = new CurrentUser("sub-ana", "Ana@School.Test", "Ana Pop");

    @Mock
    private TeacherRepository teacherRepository;

    @InjectMocks
    private TeacherAccountCommandServiceImpl service;

    @Test
    void returnsTeacherAlreadyLinkedToTheSubWithoutLookingAtTheEmail() {
        // Arrange
        Teacher ana = TeacherFixtures.ana(1L);
        ana.setAccountId("sub-ana");
        when(teacherRepository.findByAccountId("sub-ana")).thenReturn(Optional.of(ana));

        // Act
        Optional<Teacher> result = service.findOrLinkTeacher(ANA);

        // Assert
        assertThat(result).containsSame(ana);
        verify(teacherRepository, never()).findByEmailIgnoreCaseAndAccountIdIsNull("Ana@School.Test");
        verify(teacherRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void linksTheUnlinkedTeacherWithTheSameEmailAndStoresTheSub() {
        // Arrange
        Teacher ana = TeacherFixtures.ana(1L);
        when(teacherRepository.findByAccountId("sub-ana")).thenReturn(Optional.empty());
        when(teacherRepository.findByEmailIgnoreCaseAndAccountIdIsNull("Ana@School.Test"))
                .thenReturn(Optional.of(ana));
        when(teacherRepository.save(ana)).thenReturn(ana);

        // Act
        Optional<Teacher> result = service.findOrLinkTeacher(ANA);

        // Assert
        assertThat(result).containsSame(ana);
        assertThat(ana.getAccountId()).isEqualTo("sub-ana");
        verify(teacherRepository).save(ana);
    }

    @Test
    void returnsEmptyAndSavesNothingWhenNoRecordMatches() {
        // Arrange
        when(teacherRepository.findByAccountId("sub-ana")).thenReturn(Optional.empty());
        when(teacherRepository.findByEmailIgnoreCaseAndAccountIdIsNull("Ana@School.Test"))
                .thenReturn(Optional.empty());

        // Act + Assert
        assertThat(service.findOrLinkTeacher(ANA)).isEmpty();
        verify(teacherRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void returnsEmptyWithoutEmailLookupWhenTheTokenHasNoEmail() {
        // Arrange
        when(teacherRepository.findByAccountId("sub-x")).thenReturn(Optional.empty());

        // Act + Assert
        assertThat(service.findOrLinkTeacher(new CurrentUser("sub-x", null, null))).isEmpty();
        verify(teacherRepository, never()).findByEmailIgnoreCaseAndAccountIdIsNull(null);
    }
}
