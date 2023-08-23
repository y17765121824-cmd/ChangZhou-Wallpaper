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
    }
    stage('生成镜像'){
        echo '生成镜像'
    }
    stage('生成容器'){
         echo '生成容器'
    }
}