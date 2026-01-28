#!/bin/bash
# Script to migrate javax.* to jakarta.* namespaces in Flowable project
# Run this script from the project root directory

echo "Starting javax to jakarta namespace migration..."

# Define the base directory
BASE_DIR="modules"

# Function to perform sed replacement on files
replace_in_files() {
    local pattern=$1
    local replacement=$2
    local file_pattern=$3

    find "$BASE_DIR" -name "$file_pattern" -type f -exec sed -i "s/$pattern/$replacement/g" {} \;
    echo "Replaced: $pattern -> $replacement"
}

# 1. Servlet API migration
echo "Migrating javax.servlet -> jakarta.servlet..."
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/import javax\.servlet\./import jakarta.servlet./g' {} \;
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/javax\.servlet\./jakarta.servlet./g' {} \;

# 2. Persistence API migration
echo "Migrating javax.persistence -> jakarta.persistence..."
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/import javax\.persistence\./import jakarta.persistence./g' {} \;
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/javax\.persistence\./jakarta.persistence./g' {} \;

# 3. Enterprise/CDI API migration
echo "Migrating javax.enterprise -> jakarta.enterprise..."
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/import javax\.enterprise\./import jakarta.enterprise./g' {} \;
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/javax\.enterprise\./jakarta.enterprise./g' {} \;

# 4. Inject API migration
echo "Migrating javax.inject -> jakarta.inject..."
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/import javax\.inject\./import jakarta.inject./g' {} \;
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/javax\.inject\./jakarta.inject./g' {} \;

# 5. Transaction API migration
echo "Migrating javax.transaction -> jakarta.transaction..."
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/import javax\.transaction\./import jakarta.transaction./g' {} \;
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/javax\.transaction\./jakarta.transaction./g' {} \;

# 6. JMS API migration
echo "Migrating javax.jms -> jakarta.jms..."
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/import javax\.jms\./import jakarta.jms./g' {} \;
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/javax\.jms\./jakarta.jms./g' {} \;

# 7. Mail API migration
echo "Migrating javax.mail -> jakarta.mail..."
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/import javax\.mail\./import jakarta.mail./g' {} \;
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/javax\.mail\./jakarta.mail./g' {} \;
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/import com\.sun\.mail\./import org.eclipse.angus.mail./g' {} \;
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/com\.sun\.mail\./org.eclipse.angus.mail./g' {} \;

# 8. Annotation API migration
echo "Migrating javax.annotation -> jakarta.annotation..."
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/import javax\.annotation\.PostConstruct/import jakarta.annotation.PostConstruct/g' {} \;
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/import javax\.annotation\.PreDestroy/import jakarta.annotation.PreDestroy/g' {} \;
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/import javax\.annotation\.Resource/import jakarta.annotation.Resource/g' {} \;
# Note: javax.annotation.Nullable should NOT be migrated - it's from JSR-305, not Jakarta

# 9. XML Bind API migration
echo "Migrating javax.xml.bind -> jakarta.xml.bind..."
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/import javax\.xml\.bind\./import jakarta.xml.bind./g' {} \;
find "$BASE_DIR" -name "*.java" -type f -exec sed -i 's/javax\.xml\.bind\./jakarta.xml.bind./g' {} \;

# 10. Update pom.xml files for javax dependencies
echo "Updating pom.xml files..."
find "$BASE_DIR" -name "pom.xml" -type f -exec sed -i 's/<groupId>javax\.servlet<\/groupId>/<groupId>jakarta.servlet<\/groupId>/g' {} \;
find "$BASE_DIR" -name "pom.xml" -type f -exec sed -i 's/<artifactId>javax\.servlet-api<\/artifactId>/<artifactId>jakarta.servlet-api<\/artifactId>/g' {} \;
find "$BASE_DIR" -name "pom.xml" -type f -exec sed -i 's/<groupId>javax\.persistence<\/groupId>/<groupId>jakarta.persistence<\/groupId>/g' {} \;
find "$BASE_DIR" -name "pom.xml" -type f -exec sed -i 's/<artifactId>javax\.persistence-api<\/artifactId>/<artifactId>jakarta.persistence-api<\/artifactId>/g' {} \;
find "$BASE_DIR" -name "pom.xml" -type f -exec sed -i 's/<groupId>javax\.enterprise<\/groupId>/<groupId>jakarta.enterprise<\/groupId>/g' {} \;
find "$BASE_DIR" -name "pom.xml" -type f -exec sed -i 's/<artifactId>cdi-api<\/artifactId>/<artifactId>jakarta.enterprise.cdi-api<\/artifactId>/g' {} \;
find "$BASE_DIR" -name "pom.xml" -type f -exec sed -i 's/<groupId>javax\.inject<\/groupId>/<groupId>jakarta.inject<\/groupId>/g' {} \;
find "$BASE_DIR" -name "pom.xml" -type f -exec sed -i 's/<artifactId>javax\.inject<\/artifactId>/<artifactId>jakarta.inject-api<\/artifactId>/g' {} \;
find "$BASE_DIR" -name "pom.xml" -type f -exec sed -i 's/<groupId>com\.sun\.mail<\/groupId>/<groupId>org.eclipse.angus<\/groupId>/g' {} \;
find "$BASE_DIR" -name "pom.xml" -type f -exec sed -i 's/<artifactId>javax\.mail<\/artifactId>/<artifactId>angus-mail<\/artifactId>/g' {} \;

echo "Migration completed!"
echo ""
echo "Please verify the changes and run the build to check for any issues:"
echo "  mvn clean compile -DskipTests"
