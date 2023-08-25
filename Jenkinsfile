def project_name='springboot-car'
def tag = "latest"
// 执行脚本
node {
    stage('拉取代码') {
        echo '拉取代码'
        git credentialsId: 'f3134c70-4f99-45b9-8211-3bfd2de5484e', url: 'https://gitee.com/yuanjie8080/sdd-git.git'
    }
    stage('工程编译'){
        echo '工程编译'
        sh """
            PATH=/usr/local/apache-maven-3.6.3/bin:$PATH
            mvn clean package -DskipTests=true
        """
    }
    stage('镜像打包'){
        echo '镜像打包'
        sh 'docker stop springboot-car'
        sh 'docker rm -f springboot-car'
        sh 'docker rmi springboot-car'
        sh 'docker build -t springboot-car:latest .'
    }
    stage('docker的部署'){
         echo 'docker的部署'
         //镜像名称
         def imageName = "${project_name}:${tag}"
         //容器加一层挂载目录 启动容器
         sh "docker run -id --name ${project_name} -p 8090:8090 ${imageName}"
    }
}