def project_name='demo'
def tag = "latest"
// 执行脚本
node {
    stage('拉取代码') {
        echo '拉取代码'
        git credentialsId: '02a0d89e-f022-4148-a0a0-6bb84ad4c52a', url: 'https://gitee.com/yuanjie8080/sdd-git.git'
    }
    stage('工程编译'){
        echo '工程编译'
    }
    stage('镜像打包'){
        echo '镜像打包'
    }
    stage('docker的部署'){
         echo 'docker的部署'
    }
}